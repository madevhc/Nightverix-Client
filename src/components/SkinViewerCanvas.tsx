import { useEffect, useRef, useState } from "react";
import { IdleAnimation, SkinViewer } from "skinview3d";
import { getSkinInfo } from "../api";
import "./SkinPreview.css";

export default function SkinViewerCanvas({
  accountId,
  username,
}: {
  accountId: string | null;
  username: string | null;
}) {
  const [empty, setEmpty] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const viewerRef = useRef<SkinViewer | null>(null);

  useEffect(() => {
    if (!canvasRef.current) return;

    const viewer = new SkinViewer({
      canvas: canvasRef.current,
      width: 300,
      height: 360,
      zoom: 0.75,
      fov: 35,
    });
    viewer.animation = new IdleAnimation();
    viewer.autoRotate = true;
    viewer.autoRotateSpeed = 0.6;
    viewer.controls.enableZoom = false;
    viewerRef.current = viewer;

    return () => {
      viewer.dispose();
      viewerRef.current = null;
    };
  }, []);

  useEffect(() => {
    const container = containerRef.current;
    const viewer = viewerRef.current;
    if (!container || !viewer) return;

    const observer = new ResizeObserver((entries) => {
      const box = entries[0]?.contentRect;
      if (box && box.width > 0 && box.height > 0) {
        const ASPECT = 300 / 360;
        const height = Math.min(420, box.height, box.width / ASPECT);
        const width = height * ASPECT;
        viewer.setSize(width, height);
      }
    });
    observer.observe(container);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const viewer = viewerRef.current;
    if (!viewer) return;

    if (!accountId || !username) {
      viewer.loadSkin(null);
      return;
    }

    let cancelled = false;
    const local = accountId === "nightverix-local";
    setEmpty(false);
    const fallback = `https://mc-heads.net/skin/${encodeURIComponent(username)}`;

    getSkinInfo(accountId)
      .then((info) => {
        if (cancelled) return;
        if (local && !info.skin.url) {
          viewer.loadSkin(null);
          setEmpty(true);
          return;
        }
        const url = info.skin.url ?? fallback;
        viewer
          .loadSkin(url, { model: info.skin.variant === "slim" ? "slim" : "default" })
          .catch(() => {
            if (!cancelled) {
              if (local) {
                viewer.loadSkin(null);
                setEmpty(true);
              } else viewer.loadSkin(fallback).catch(() => {});
            }
          });
      })
      .catch(() => {
        if (!cancelled) {
          if (local) {
            viewer.loadSkin(null);
            setEmpty(true);
          } else viewer.loadSkin(fallback).catch(() => {});
        }
      });

    return () => {
      cancelled = true;
    };
  }, [accountId, username]);

  return (
    <div ref={containerRef} className="skin-preview">
      <canvas ref={canvasRef} />
      {empty && <span className="skin-preview__empty">Elige un PNG para ver tu skin local</span>}
    </div>
  );
}
