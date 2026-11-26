import Foundation
import ImageIO
import LocalAuthentication
import Security
import UIKit
import UniformTypeIdentifiers
import Vision

/// Hardened iOS Pure-Swift Share Extension & Secure Enclave Signer (`Claude P1 #11 + P2` + `Codex P2`):
/// - Zero WebView (`<= 80 MB` RAM ceiling via `CGImageSourceCreateThumbnailAtIndex`).
/// - Rejects payloads `> 4096` chars instead of truncating (preserving cross-platform SHA-256 parity).
/// - Writes atomic per-entry JSON files with `.completeUntilFirstUserAuthentication` inside the App Group
///   container and ONLY shows "Guardado ✓" when disk write succeeds!
/// - `enrollOrLoadKey()` checks `SecItemCopyMatching` first so keys never accumulate, and binds
///   `LAContext.localizedReason` directly to natively parsed `titularDestino + importeMinor`!
final class ZensyShareExtensionViewController: UIViewController {

  private static let appGroupId = "group.com.zensy.bolivia.vault"
  private static let maxPayloadChars = 4096

  override func viewDidAppear(_ animated: Bool) {
    super.viewDidAppear(animated)
    extractSharedQrWithinMemoryBudget()
  }

  private func extractSharedQrWithinMemoryBudget() {
    guard
      let item = extensionContext?.inputItems.first as? NSExtensionItem,
      let attachments = item.attachments,
      !attachments.isEmpty
    else {
      completeWithBanner("No se encontró contenido compatible.")
      return
    }

    if attachments.count > 1 {
      completeWithBanner("Comparte una sola captura de QR a la vez para evitar ambigüedad.")
      return
    }

    let provider = attachments[0]
    if provider.hasItemConformingToTypeIdentifier(UTType.image.identifier) {
      provider.loadFileRepresentation(forTypeIdentifier: UTType.image.identifier) { [weak self] url, _ in
        guard let self = self, let fileUrl = url else {
          self?.completeWithBanner("No se pudo leer la imagen compartida.")
          return
        }
        self.downsampleAndScanQr(at: fileUrl)
      }
    } else if provider.hasItemConformingToTypeIdentifier(UTType.plainText.identifier) {
      provider.loadItem(forTypeIdentifier: UTType.plainText.identifier, options: nil) { [weak self] data, _ in
        guard let self = self else { return }
        let trimmed = (data as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !trimmed.isEmpty, trimmed.count <= Self.maxPayloadChars else {
          self.completeWithBanner("Texto vacío o excede el tamaño máximo permitido.")
          return
        }
        if self.writeAtomicQueueFile(rawQr: trimmed, qrCount: 1) {
          self.completeWithBanner("Guardado en tu Bóveda Zensy ✓")
        } else {
          self.completeWithBanner("Error al acceder al contenedor seguro App Group.")
        }
      }
    } else {
      completeWithBanner("Formato no admitido.")
    }
  }

  private func downsampleAndScanQr(at fileUrl: URL) {
    let sourceOpts = [kCGImageSourceShouldCache: false] as CFDictionary
    guard let source = CGImageSourceCreateWithURL(fileUrl as CFURL, sourceOpts) else {
      completeWithBanner("Imagen inválida.")
      return
    }
    let thumbOpts = [
      kCGImageSourceCreateThumbnailFromImageAlways: true,
      kCGImageSourceShouldCacheImmediately: true,
      kCGImageSourceCreateThumbnailWithTransform: true,
      kCGImageSourceThumbnailMaxPixelSize: 1280
    ] as CFDictionary

    guard let cgImage = CGImageSourceCreateThumbnailAtIndex(source, 0, thumbOpts) else {
      completeWithBanner("No se pudo procesar la captura.")
      return
    }

    let request = VNDetectBarcodesRequest { [weak self] req, _ in
      guard let self = self else { return }
      let observations = (req.results as? [VNBarcodeObservation]) ?? []
      let totalDetected = observations.count
      let payloads = observations.compactMap {
        $0.payloadStringValue?.trimmingCharacters(in: .whitespacesAndNewlines)
      }.filter { !$0.isEmpty }

      guard let first = payloads.first else {
        self.completeWithBanner("No se detectó un código QR legible.")
        return
      }
      guard first.count <= Self.maxPayloadChars else {
        self.completeWithBanner("Código QR excede el límite de seguridad.")
        return
      }
      if self.writeAtomicQueueFile(rawQr: first, qrCount: totalDetected) {
        self.completeWithBanner("Guardado en tu Bóveda Zensy ✓ — Abre Zensy para verificar titular")
      } else {
        self.completeWithBanner("No se pudo guardar en el contenedor seguro App Group.")
      }
    }
    request.symbologies = [.qr]

    let handler = VNImageRequestHandler(cgImage: cgImage, options: [:])
    do {
      try handler.perform([request])
    } catch {
      completeWithBanner("Error al analizar el código QR en el dispositivo.")
    }
  }

  private func writeAtomicQueueFile(rawQr: String, qrCount: Int) -> Bool {
    guard
      let containerUrl = FileManager.default.containerURL(
        forSecurityApplicationGroupIdentifier: Self.appGroupId)
    else {
      return false
    }
    let queueDir = containerUrl.appendingPathComponent("PendingQrVaultQueue", isDirectory: true)
    do {
      try FileManager.default.createDirectory(at: queueDir, withIntermediateDirectories: true)
      let id = "ios_intake_\(UUID().uuidString.prefix(12))"
      let fileUrl = queueDir.appendingPathComponent("\(id).json")
      let payload: [String: Any] = [
        "id": id,
        "rawQr": rawQr,
        "qrCount": qrCount,
        "receivedAtEpochMs": Int64(Date().timeIntervalSince1970 * 1000)
      ]
      let data = try JSONSerialization.data(withJSONObject: payload, options: [])
      try data.write(to: fileUrl, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
      return true
    } catch {
      return false
    }
  }

  private func completeWithBanner(_ message: String) {
    DispatchQueue.main.async { [weak self] in
      let alert = UIAlertController(title: "Zensy Bolivia", message: message, preferredStyle: .alert)
      self?.present(alert, animated: true)
      DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) {
        self?.extensionContext?.completeRequest(returningItems: [], completionHandler: nil)
      }
    }
  }
}

enum ZensySecureEnclaveTransactionSigner {
  private static let keyTag = "com.zensy.bolivia.se.p256.tx".data(using: .utf8)!

  static func enrollOrLoadKey() throws -> SecKey {
    let query: [String: Any] = [
      kSecClass as String: kSecClassKey,
      kSecAttrApplicationTag as String: keyTag,
      kSecAttrKeyType as String: kSecAttrKeyTypeECSECPrimeRandom,
      kSecReturnRef as String: true
    ]
    var item: CFTypeRef?
    let status = SecItemCopyMatching(query as CFDictionary, &item)
    if status == errSecSuccess, let existing = item {
      return (existing as! SecKey)
    }

    var error: Unmanaged<CFError>?
    guard let access = SecAccessControlCreateWithFlags(
      kCFAllocatorDefault,
      kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
      [.privateKeyUsage, .biometryCurrentSet],
      &error
    ) else {
      throw error!.takeRetainedValue() as Error
    }

    let attributes: [String: Any] = [
      kSecAttrKeyType as String: kSecAttrKeyTypeECSECPrimeRandom,
      kSecAttrKeySizeInBits as String: 256,
      kSecAttrTokenID as String: kSecAttrTokenIDSecureEnclave,
      kSecPrivateKeyAttrs as String: [
        kSecAttrIsPermanent as String: true,
        kSecAttrApplicationTag as String: keyTag,
        kSecAttrAccessControl as String: access
      ]
    ]
    guard let privateKey = SecKeyCreateRandomKey(attributes as CFDictionary, &error) else {
      throw error!.takeRetainedValue() as Error
    }
    return privateKey
  }

  /// Parses `canonicalJson` natively (`Claude P1 #11`) and binds `LAContext.localizedReason`
  /// to the exact recipient and amount bytes being signed!
  static func signCanonicalDigestBoundToView(_ canonicalJson: String) throws -> Data {
    let data = Data(canonicalJson.utf8)
    guard
      let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any],
      let titular = obj["titularDestino"] as? String,
      let eif = obj["codEIF"] as? String,
      let cuenta = obj["cuentaDestino"] as? String,
      let minor = obj["importeMinor"] as? Int64,
      !titular.isEmpty,
      minor > 0
    else {
      throw NSError(domain: "ZensyDynamicLinking", code: 400, userInfo: nil)
    }
    let moneda = (obj["codMoneda"] as? String) ?? "BOB"
    let amountStr = String(format: "%@ %lld.%02lld", moneda, minor / 100, minor % 100)

    let context = LAContext()
    context.localizedReason = "Autorizar \(amountStr) a \(titular) (\(eif) \(cuenta))"

    let query: [String: Any] = [
      kSecClass as String: kSecClassKey,
      kSecAttrApplicationTag as String: keyTag,
      kSecAttrKeyType as String: kSecAttrKeyTypeECSECPrimeRandom,
      kSecUseAuthenticationContext as String: context,
      kSecReturnRef as String: true
    ]
    var keyRef: CFTypeRef?
    guard SecItemCopyMatching(query as CFDictionary, &keyRef) == errSecSuccess, let secKey = keyRef else {
      throw NSError(domain: "ZensyDynamicLinking", code: 404, userInfo: nil)
    }

    var error: Unmanaged<CFError>?
    guard let sig = SecKeyCreateSignature(
      (secKey as! SecKey),
      .ecdsaSignatureMessageX962SHA256,
      data as CFData,
      &error
    ) else {
      throw error!.takeRetainedValue() as Error
    }
    return sig as Data
  }
}
