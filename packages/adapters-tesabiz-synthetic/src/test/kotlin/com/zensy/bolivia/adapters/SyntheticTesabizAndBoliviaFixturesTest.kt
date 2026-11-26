package com.zensy.bolivia.adapters

import com.zensy.bolivia.ports.RailSettlementStage
import com.zensy.bolivia.ports.UserId
import com.zensy.bolivia.ports.VaultState
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SyntheticTesabizAndBoliviaFixturesTest {

  @Test
  fun `supports read-qr, tenant-isolated reset, single-use idempotency, static QR, and CIDRE 70s reconciliation`() {
    val adapter = SyntheticTesabizQrRailAdapter()
    val userA = UserId("u_a")
    val userB = UserId("u_b")

    SyntheticTesabizQrRailAdapter.defaultVerifiedMerchants().size shouldBe 5

    val legit = requireNotNull(adapter.readQr(SyntheticTesabizQrRailAdapter.QR_FARMACORP_LEGIT))
    adapter.payQr(userA, legit, "TX-001").vaultState shouldBe VaultState.PAGADO
    adapter.payQr(userA, legit, "TX-001").vaultState shouldBe VaultState.PAGADO
    shouldThrow<IllegalStateException> { adapter.payQr(userA, legit, "TX-002") }

    // Resetting userB MUST NOT wipe userA's idempotency history (`Claude P1 #5` + `Codex P1 #6`)!
    adapter.resetForUser(userB)
    shouldThrow<IllegalStateException> { adapter.payQr(userA, legit, "TX-003") }

    val cidre =
        requireNotNull(adapter.readQr(SyntheticTesabizQrRailAdapter.QR_CIDRE_SILENT_TIMEOUT))
    val pending = adapter.payQr(userA, cidre, "TX-CIDRE-1")
    pending.vaultState shouldBe VaultState.EN_PROCESO
    pending.stage shouldBe RailSettlementStage.TIMEOUT_PENDING_STATUS

    val reconciled = adapter.queryPaymentStatus(userA, cidre.idQR, "TX-CIDRE-1")
    reconciled.vaultState shouldBe VaultState.PAGADO

    val staticQr =
        requireNotNull(adapter.readQr(SyntheticTesabizQrRailAdapter.QR_STATIC_REUSABLE_MARKET))
    adapter.payQr(userA, staticQr, "TX-ST-1").vaultState shouldBe VaultState.PAGADO
    adapter.payQr(userA, staticQr, "TX-ST-2").vaultState shouldBe VaultState.PAGADO

    adapter.queryPaymentStatus(userA, "UNKNOWN", "UNKNOWN").vaultState shouldBe VaultState.PENDIENTE

    val partnerCart = SyntheticFarmacorpPartnerCartAdapter(adapter)
    val ord =
        partnerCart.requestPartnerOrderQr(
            "farmacorp",
            com.zensy.bolivia.ports.BoliviaCityCode.SCZ,
            9_650L,
            "4829104",
            "FLORES MAMANI")
    adapter.readQr(ord.rawQr)?.importeMinor shouldBe 9_650L
    shouldThrow<IllegalArgumentException> {
      partnerCart.requestPartnerOrderQr(
          "other", com.zensy.bolivia.ports.BoliviaCityCode.SCZ, 5_000L, "4829104", "X")
    }
  }
}
