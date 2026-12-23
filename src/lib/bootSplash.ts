export function dismissBootSplash() {
  const splash = document.getElementById("nightverix-boot");
  if (!splash || splash.classList.contains("nv-boot--exit")) return;

  splash.classList.add("nv-boot--exit");
  window.setTimeout(() => splash.remove(), 340);
}
