export function PaperPlaneGraphic() {
  return (
    <svg
      className="flying-plane__svg"
      viewBox="0 0 54 54"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      focusable="false"
    >
      <defs>
        <filter id="plane-glow" x="-20%" y="-20%" width="140%" height="140%">
          <feDropShadow dx="0" dy="4" stdDeviation="6" floodColor="#7773ff" floodOpacity="0.65" />
        </filter>
      </defs>
      <g filter="url(#plane-glow)">
        <polygon points="48,6 6,24 24,30" fill="#a49eff" />
        <polygon points="48,6 24,30 30,48" fill="#756ff7" />
        <polygon points="24,30 28,39 30,48" fill="#4d46d4" />
        <polygon points="48,6 18,22 24,30" fill="#c3bfff" opacity="0.8" />
        <line
          x1="48"
          y1="6"
          x2="24"
          y2="30"
          stroke="#ffffff"
          strokeWidth="1.2"
          strokeLinecap="round"
          opacity="0.9"
        />
      </g>
    </svg>
  );
}
