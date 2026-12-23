import { lazy, Suspense } from "react";

const SkinViewerCanvas = lazy(() => import("./SkinViewerCanvas"));

export function SkinPreview(props: { accountId: string | null; username: string | null }) {
  return (
    <Suspense fallback={<div style={{ flex: 1 }} />}>
      <SkinViewerCanvas {...props} />
    </Suspense>
  );
}
