import { useState } from 'react';

export type DeviceId = 'zeb_thunder' | 'nord_buds_3r' | 'makpower';

export function JoybeatLogoSvg({ size = 34 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 48 48"
      fill="none"
      aria-label="Joybeat logo"
      className="shrink-0"
    >
      <circle cx="24" cy="24" r="20" fill="#141C24" />
      <circle
        cx="24"
        cy="24"
        r="18.5"
        stroke="url(#jb_ring)"
        strokeWidth="1.8"
      />
      <path
        d="M14 24H17.5L20.2 15L23.8 33L27.2 19L30.2 27L34 24"
        stroke="#2EC4B6"
        strokeWidth="2.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="20.2" cy="11.2" r="1.9" fill="#F59E0B" />
      <defs>
        <linearGradient id="jb_ring" x1="6" y1="6" x2="42" y2="42" gradientUnits="userSpaceOnUse">
          <stop stopColor="#2EC4B6" />
          <stop offset="1" stopColor="#38BDF8" />
        </linearGradient>
      </defs>
    </svg>
  );
}

/** Custom-crafted SVG mirroring android-project/app/src/main/res/drawable/ic_device_makpower.xml */
export function MakpowerVectorIcon({ className = 'w-full h-full' }: { className?: string }) {
  return (
    <svg viewBox="0 0 160 160" fill="none" className={className} aria-label="Makpower wired earphones">
      <circle cx="80" cy="80" r="62" fill="#13222B" fillOpacity="0.58" />
      <path d="M48 54C46 74 52 92 78 100" stroke="#38BDF8" strokeWidth="3.6" strokeLinecap="round" />
      <path d="M112 54C114 74 108 92 82 100" stroke="#38BDF8" strokeWidth="3.6" strokeLinecap="round" />
      <path
        d="M80 104C80 118 68 128 84 136C96 142 110 136 112 126"
        stroke="#2EC4B6"
        strokeWidth="3.8"
        strokeLinecap="round"
      />
      <path
        d="M80 104C80 118 68 128 84 136C96 142 110 136 112 126"
        stroke="#A5F3FC"
        strokeWidth="1"
        strokeOpacity="0.65"
        strokeLinecap="round"
      />
      <path
        d="M107 67L115 69C117 69.5 118 71.5 117.5 73.5L114.5 85.5C114 87.5 112 88.5 110 88L102 86C100 85.5 99 83.5 99.5 81.5L102.5 69.5C103 67.5 105 66.5 107 67Z"
        fill="#1E293B"
        stroke="#64748B"
        strokeWidth="1.5"
      />
      <circle cx="108.5" cy="75.5" r="1.6" fill="#38BDF8" />
      <circle cx="107.2" cy="81.2" r="1.3" fill="#94A3B8" />
      <path
        d="M73 96H87L84.5 107C84 109 82.2 110 80 110C77.8 110 76 109 75.5 107Z"
        fill="#CBD5E1"
        stroke="#475569"
        strokeWidth="1.4"
      />
      <path d="M76 99.5H84" stroke="#2EC4B6" strokeWidth="1.8" strokeLinecap="round" />
      <path
        d="M107 118H117V128C117 130 115.5 131 112 131C108.5 131 107 130 107 128Z"
        fill="#94A3B8"
        stroke="#334155"
        strokeWidth="1.3"
      />
      <rect x="110.2" y="102" width="3.6" height="16" fill="#FBBF24" />
      <path d="M110.2 106.5H113.8M110.2 110.5H113.8M110.2 114.2H113.8" stroke="#1E293B" strokeWidth="1.2" />
      <path d="M110.2 102L112 97.5L113.8 102Z" fill="#F59E0B" />
      <rect x="45" y="48" width="6" height="12" fill="#334155" />
      <path
        d="M36 36C36 27 44 23 53 27L60 31C65 34 66 42 61 47L53 51C44 54 36 48 36 36Z"
        fill="#E2E8F0"
        stroke="#64748B"
        strokeWidth="1.4"
      />
      <path
        d="M39 36.5C39 30.5 44 28 49.5 30.5C53 32.2 53 41.8 49.5 43.5C44 46 39 42.5 39 36.5Z"
        fill="#1E293B"
      />
      <circle cx="42.5" cy="37" r="3" fill="#2EC4B6" />
      <path
        d="M58 31C63 28 69 30 70.5 35.5C71.5 40.5 67.5 45.5 62.5 45C60.5 44.8 59.5 43 59 41.5C58 38 57.5 34 58 31Z"
        fill="#38BDF8"
        fillOpacity="0.9"
        stroke="#0284C7"
        strokeWidth="1.2"
      />
      <rect x="109" y="48" width="6" height="12" fill="#334155" />
      <path
        d="M124 36C124 27 116 23 107 27L100 31C95 34 94 42 99 47L107 51C116 54 124 48 124 36Z"
        fill="#E2E8F0"
        stroke="#64748B"
        strokeWidth="1.4"
      />
      <path
        d="M121 36.5C121 30.5 116 28 110.5 30.5C107 32.2 107 41.8 110.5 43.5C116 46 121 42.5 121 36.5Z"
        fill="#1E293B"
      />
      <circle cx="117.5" cy="37" r="3" fill="#2EC4B6" />
      <path
        d="M102 31C97 28 91 30 89.5 35.5C88.5 40.5 92.5 45.5 97.5 45C99.5 44.8 100.5 43 101 41.5C102 38 102.5 34 102 31Z"
        fill="#38BDF8"
        fillOpacity="0.9"
        stroke="#0284C7"
        strokeWidth="1.2"
      />
    </svg>
  );
}

export function DeviceImage({
  deviceId,
  className = 'w-full h-full object-contain',
}: {
  deviceId: DeviceId;
  className?: string;
}) {
  const [failed, setFailed] = useState(false);

  if (deviceId === 'makpower') {
    return <MakpowerVectorIcon className={className} />;
  }

  const src =
    deviceId === 'zeb_thunder'
      ? '/assets/aistudio/ic_device_zeb_thunder_dd699f6d.png'
      : '/assets/aistudio/ic_device_nord_buds_e0a7e9d5.png';
  const alt = deviceId === 'zeb_thunder' ? 'Zebronics Zeb-Thunder' : 'OnePlus Nord Buds 3r';

  if (failed) {
    return (
      <div className="flex h-full w-full items-center justify-center rounded-xl bg-slate-800/80 text-xs font-medium text-slate-300">
        {deviceId === 'zeb_thunder' ? 'Zeb' : 'Nord'}
      </div>
    );
  }

  return (
    <img
      src={src}
      alt={alt}
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
      className={className}
    />
  );
}
