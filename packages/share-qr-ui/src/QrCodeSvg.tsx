import React, { useMemo } from "react";
import qrcode from "qrcode-generator";

export interface QrCodeSvgProps {
  payload: string;
  sizePx?: number;
  ariaLabel?: string;
  testId?: string;
}

/**
 * ISO/IEC 18004 compliant SVG QR renderer with 4-module quiet zone for
 * reliable scanning by Bolivian Simple QR banking apps.
 */
export const QrCodeSvg: React.FC<QrCodeSvgProps> = ({
  payload,
  sizePx = 176,
  ariaLabel = "Código QR Simple Bolivia",
  testId = "bolivia-qr-svg"
}) => {
  const modules = useMemo(() => {
    try {
      const qr = qrcode(0, "M");
      qr.addData(payload || "ZENSY-BOLIVIA-QR");
      qr.make();
      const count = qr.getModuleCount();
      const rects: Array<{ x: number; y: number }> = [];
      for (let r = 0; r < count; r++) {
        for (let c = 0; c < count; c++) {
          if (qr.isDark(r, c)) rects.push({ x: c, y: r });
        }
      }
      return { count, rects };
    } catch {
      return { count: 21, rects: [] };
    }
  }, [payload]);

  const pad = 4;
  const vb = modules.count + pad * 2;
  return (
    <svg
      role="img"
      aria-label={ariaLabel}
      data-testid={testId}
      width={sizePx}
      height={sizePx}
      viewBox={`0 0 ${vb} ${vb}`}
      style={{
        display: "block",
        maxWidth: "100%",
        height: "auto",
        backgroundColor: "#FFFFFF",
        borderRadius: "12px",
        border: "1px solid #CBD5E1"
      }}
    >
      <rect x={0} y={0} width={vb} height={vb} fill="#FFFFFF" />
      {modules.rects.map((cell, idx) => (
        <rect key={idx} x={cell.x + pad} y={cell.y + pad} width={1} height={1} fill="#0F172A" />
      ))}
    </svg>
  );
};

export default QrCodeSvg;
