import { useRef } from 'react';
import {
  BatteryCharging,
  Bluetooth,
  Cable,
  Maximize2,
  Moon,
  Pause,
  Play,
  Radar,
  RefreshCw,
  Sun,
  Volume2,
} from 'lucide-react';
import { DeviceId, DeviceImage, JoybeatLogoSvg } from './DeviceIcons';
import { SolarData } from '../utils/solar';

export type PhoneSection = 'devices' | 'graphs' | 'logs' | 'diagnostics';
export type LogSeverity = 'Connected' | 'Disconnected' | 'Scan' | 'Unknown' | 'Info';
export type LogFilter = 'All' | 'Connections' | 'Scans' | 'Alerts' | 'System';

export interface DeviceAnalyticsData {
  connectCount: number;
  disconnectCount: number;
  totalSessionsCount: number;
  firstSessionDurationSec: number | null;
  total24hConnectedSec: number;
  weakSignalDrops: number;
  suddenDisconnects: number;
  manualDisconnects: number;
}

export interface SimDevice {
  id: DeviceId;
  displayName: string;
  shortName: string;
  subtitle: string;
  transport: string;
  isWired: boolean;
  accent: string;
  connected: boolean;
  batteryPercent: number | null;
  rssiDbm: number | null;
  signalLabel: string;
  signalBars: number;
  sampleRate: string;
  analytics: DeviceAnalyticsData;
}

export interface SimLog {
  id: number;
  time: string;
  timestampMs: number;
  severity: LogSeverity;
  deviceName: string;
  detail: string;
  durationLabel?: string;
  reasonLabel?: string;
}

export interface HourlyActivityItem {
  hour: number;
  connectedTicks: number;
  volumePercent: number;
  accent?: string;
}

export interface UnknownAlertData {
  name: string;
  address: string;
  rssiDbm: number;
}

export function formatSec(sec: number | null): string {
  if (sec === null || sec <= 0) return '--';
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  if (h > 0) return `${h}h ${m}m`;
  if (m > 0) return `${m}m ${s}s`;
  return `${s}s`;
}

interface AndroidPhonePreviewProps {
  devices: Record<DeviceId, SimDevice>;
  selectedId: DeviceId;
  primaryId: DeviceId | null;
  section: PhoneSection;
  autoSlideEnabled: boolean;
  autoSlidePausedReason: string | null;
  autoScanEnabled: boolean;
  isNightMode: boolean;
  systemVolume: number;
  isScanning: boolean;
  solar: SolarData;
  clockLabel: string;
  hourlyActivity: HourlyActivityItem[];
  logs: SimLog[];
  purgedCount: number;
  logFilter: LogFilter;
  snackbar: string | null;
  popupId: DeviceId | null;
  unknownAlert: UnknownAlertData | null;
  onSelectSection: (s: PhoneSection) => void;
  onToggleAutoSlide: () => void;
  onToggleAutoScan: () => void;
  onToggleNightMode: () => void;
  onSetLogScrollPause: (paused: boolean) => void;
  onSelectDevice: (id: DeviceId) => void;
  onScan: () => void;
  onPurgeOld: () => void;
  onOpenPopup: (id: DeviceId) => void;
  onClosePopup: () => void;
  onDismissUnknown: () => void;
  onFilterLogs: (filter: LogFilter) => void;
  onClearLogs: () => void;
}

const ORDERED_IDS: DeviceId[] = ['zeb_thunder', 'nord_buds_3r', 'makpower'];
const SECTIONS: Array<{ key: PhoneSection; label: string }> = [
  { key: 'devices', label: 'Devices' },
  { key: 'graphs', label: 'Graphs' },
  { key: 'logs', label: 'Logs' },
  { key: 'diagnostics', label: 'Diagnostics' },
];

export function AndroidPhonePreview(props: AndroidPhonePreviewProps) {
  const {
    devices,
    selectedId,
    primaryId,
    section,
    autoSlideEnabled,
    autoSlidePausedReason,
    autoScanEnabled,
    isNightMode,
    systemVolume,
    isScanning,
    solar,
    clockLabel,
    hourlyActivity,
    logs,
    purgedCount,
    logFilter,
    snackbar,
    popupId,
    unknownAlert,
    onSelectSection,
    onToggleAutoSlide,
    onToggleAutoScan,
    onToggleNightMode,
    onSetLogScrollPause,
    onSelectDevice,
    onScan,
    onPurgeOld,
    onOpenPopup,
    onClosePopup,
    onDismissUnknown,
    onFilterLogs,
    onClearLogs,
  } = props;

  const logScrollTimer = useRef<number | null>(null);
  const active = devices[selectedId];
  const sectionIdx = SECTIONS.findIndex((s) => s.key === section);
  const popupDevice = popupId ? devices[popupId] : null;
  const volSteps = `${Math.round((systemVolume / 100) * 15)}/15`;

  const filteredLogs = logs.filter((entry) => {
    if (logFilter === 'All') return true;
    if (logFilter === 'Connections') return entry.severity === 'Connected' || entry.severity === 'Disconnected';
    if (logFilter === 'Scans') return entry.severity === 'Scan';
    if (logFilter === 'Alerts') return entry.severity === 'Unknown';
    return entry.severity === 'Info';
  });

  // Color tokens synced with Android JoybeatPalette (Night glassmorphism vs high-contrast Day)
  const bg = isNightMode ? '#0a0e15' : '#f2f5f9';
  const surface = isNightMode ? 'rgba(20, 27, 37, 0.85)' : '#ffffff';
  const surfaceElevated = isNightMode ? 'rgba(28, 37, 51, 0.92)' : '#f8fafc';
  const border = isNightMode ? '#2c3a4f' : '#d5dce6';
  const textPrimary = isNightMode ? '#f1f5f9' : '#0f172a';
  const textSecondary = isNightMode ? '#94a3b8' : '#475569';
  const textMuted = '#64748b';
  const teal = isNightMode ? '#2EC4B6' : '#0D9488';
  const onTeal = isNightMode ? '#05201E' : '#FFFFFF';
  const amber = isNightMode ? '#F59E0B' : '#D97706';
  const coral = isNightMode ? '#F87171' : '#DC2626';

  // Solar SVG coordinates
  const svgW = 300;
  const svgH = 90;
  const padX = 16;
  const horizonY = 70;
  const peakH = 54;
  const spanW = svgW - padX * 2;
  const steps = 40;
  const progressIdx = Math.round(solar.dayProgress * steps);
  const arcPts: Array<[number, number]> = [];
  for (let i = 0; i <= steps; i++) {
    const t = i / steps;
    arcPts.push([padX + spanW * t, horizonY - Math.sin(t * Math.PI) * peakH]);
  }
  const fullPath = arcPts.map(([x, y], i) => `${i === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`).join(' ');
  const markerX = padX + spanW * solar.dayProgress;
  const markerY = horizonY - Math.sin(solar.dayProgress * Math.PI) * peakH;
  const activePts = arcPts.slice(0, progressIdx + 1);
  activePts.push([markerX, markerY]);
  const activePath = activePts.map(([x, y], i) => `${i === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`).join(' ');
  const areaPath = `${activePath} L${markerX.toFixed(1)},${horizonY} L${padX},${horizonY} Z`;

  // 24h Activity SVG coordinates
  const actW = 300;
  const actH = 88;
  const actBottom = 78;
  const actUsable = 64;
  const colW = actW / 24;
  const maxTicks = Math.max(4, ...hourlyActivity.map((h) => h.connectedTicks));
  const nowDate = new Date();
  const nowHour = nowDate.getHours();
  const nowX = (nowHour + nowDate.getMinutes() / 60) * colW;
  const volPts = hourlyActivity
    .filter((h) => h.volumePercent > 0)
    .map((h) => `${(h.hour * colW + colW / 2).toFixed(1)},${(actBottom - (h.volumePercent / 100) * actUsable).toFixed(1)}`)
    .join(' ');

  const handleLogScroll = () => {
    onSetLogScrollPause(true);
    if (logScrollTimer.current) window.clearTimeout(logScrollTimer.current);
    logScrollTimer.current = window.setTimeout(() => onSetLogScrollPause(false), 1800);
  };

  return (
    <div
      className="relative mx-auto w-full max-w-[396px] overflow-hidden rounded-[42px] border-[7px] border-[#1f2937] shadow-2xl shadow-black/50 transition-colors"
      style={{ backgroundColor: bg, color: textPrimary }}
    >
      {/* Status bar */}
      <div className="flex items-center justify-between px-6 pt-3 pb-1 font-mono text-[11px]" style={{ color: textSecondary }}>
        <span>{clockLabel.slice(0, 5)}</span>
        <div className="h-2.5 w-16 rounded-full" style={{ backgroundColor: border }} />
        <span>5G · 88%</span>
      </div>

      {/* Top Bar: Joybeat Logo + Day/Night Toggle + Radar Scan */}
      <div className="flex items-center justify-between px-4 py-2">
        <div className="flex items-center gap-2">
          <JoybeatLogoSvg size={30} />
          <span className="font-display text-[19px] font-bold tracking-tight" style={{ color: textPrimary }}>
            Joy<span style={{ color: teal }}>beat</span>
          </span>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onToggleNightMode}
            aria-label={isNightMode ? 'Switch to Day Mode' : 'Switch to Night Mode'}
            className="flex h-9 w-9 items-center justify-center rounded-full border transition-colors cursor-pointer"
            style={{ backgroundColor: surfaceElevated, borderColor: border, color: textPrimary }}
          >
            {isNightMode ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
          </button>

          <button
            type="button"
            onClick={onScan}
            aria-label="Scan audio devices"
            className="relative flex h-9 w-9 items-center justify-center rounded-full border transition-colors cursor-pointer"
            style={{
              backgroundColor: isScanning ? `${teal}24` : surfaceElevated,
              borderColor: isScanning ? teal : border,
              color: isScanning ? teal : textPrimary,
            }}
          >
            {isScanning && (
              <>
                <span className="pointer-events-none absolute inset-0 rounded-full border-2 animate-joybeat-radar-1" style={{ borderColor: teal }} />
                <span className="pointer-events-none absolute inset-0 rounded-full border animate-joybeat-radar-2" style={{ borderColor: teal }} />
              </>
            )}
            <RefreshCw className={`h-4 w-4 ${isScanning ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {/* 4-Section Side-Slide Tab Bar + Auto-Slide Toggle */}
      <div className="flex items-center gap-1.5 px-4 pb-2.5">
        {SECTIONS.map((s) => {
          const isActive = s.key === section;
          return (
            <button
              key={s.key}
              type="button"
              onClick={() => onSelectSection(s.key)}
              className="flex-1 rounded-lg border py-1.5 font-mono text-[10px] font-semibold transition-colors cursor-pointer whitespace-nowrap"
              style={{
                backgroundColor: isActive ? teal : surface,
                borderColor: isActive ? teal : border,
                color: isActive ? onTeal : textSecondary,
              }}
            >
              {s.label}
            </button>
          );
        })}

        <button
          type="button"
          onClick={onToggleAutoSlide}
          aria-label="Toggle Auto-Slide"
          title={autoSlidePausedReason ?? (autoSlideEnabled ? 'Auto-Slide On' : 'Auto-Slide Off')}
          className="flex h-[28px] w-[28px] shrink-0 items-center justify-center rounded-lg border cursor-pointer"
          style={{
            backgroundColor: autoSlideEnabled ? `${teal}24` : surface,
            borderColor: autoSlideEnabled ? teal : border,
            color: autoSlideEnabled ? teal : textMuted,
          }}
        >
          {autoSlideEnabled && !autoSlidePausedReason ? <Pause className="h-3.5 w-3.5" /> : <Play className="h-3.5 w-3.5" />}
        </button>
      </div>

      {/* Horizontal Side-Slide Pager preserving ALL 4 separate sections */}
      <div className="overflow-hidden">
        <div
          className="flex transition-transform duration-300 ease-out"
          style={{ transform: `translateX(-${sectionIdx * 100}%)` }}
        >
          {/* PAGE 1: DEVICES (Hero + ALL 3 devices shown separately at once with independent analytics) */}
          <div className="w-full shrink-0 max-h-[630px] overflow-y-auto px-4 pb-6 space-y-3">
            {/* Primary Connected Hero Card — NO Test button anywhere */}
            <div
              className="flex items-center justify-between gap-2 rounded-3xl border p-4"
              style={{
                background: isNightMode
                  ? 'linear-gradient(135deg, rgba(28,37,51,0.95), rgba(20,27,37,0.9))'
                  : 'linear-gradient(135deg, #ffffff, #f1f5f9)',
                borderColor: primaryId === active.id ? `${active.accent}aa` : border,
              }}
            >
              <div className="min-w-0 flex-1 space-y-1">
                <div className="flex items-center gap-1.5 text-[11px] font-medium" style={{ color: active.connected ? active.accent : textSecondary }}>
                  {active.isWired ? <Cable className="h-3.5 w-3.5 shrink-0" /> : <Bluetooth className="h-3.5 w-3.5 shrink-0" />}
                  <span className="truncate">
                    {primaryId === active.id ? 'Primary output · Connected' : active.connected ? 'Connected' : 'Disconnected'}
                  </span>
                </div>
                <h3 className="font-display text-[18px] font-bold leading-tight" style={{ color: textPrimary }}>
                  {active.displayName}
                </h3>
                <p className="text-[10.5px]" style={{ color: textSecondary }}>
                  {active.subtitle} · {active.transport}
                </p>
                <div className="flex items-center gap-3 pt-1.5 font-mono text-[12px] tabular-nums">
                  <span className="flex items-center gap-1" style={{ color: active.connected ? textPrimary : textMuted }}>
                    <Volume2 className="h-3.5 w-3.5" />
                    {active.connected ? `${systemVolume}%` : '--'}
                  </span>
                  {!active.isWired && (
                    <span className="flex items-center gap-1" style={{ color: active.connected && active.batteryPercent !== null ? active.accent : textMuted }}>
                      <BatteryCharging className="h-3.5 w-3.5" />
                      {active.connected && active.batteryPercent !== null ? `${active.batteryPercent}%` : '--'}
                    </span>
                  )}
                </div>
              </div>

              <button
                type="button"
                onClick={() => onOpenPopup(active.id)}
                aria-label={`Expand ${active.displayName} floating card`}
                className="relative flex h-[106px] w-[104px] shrink-0 items-center justify-center cursor-pointer"
              >
                <span
                  className="pointer-events-none absolute h-20 w-20 rounded-full blur-md"
                  style={{ background: `radial-gradient(circle, ${active.accent}${active.connected ? '44' : '1f'} 0%, transparent 72%)` }}
                />
                <div className="h-[96px] w-[96px] animate-joybeat-hero">
                  <DeviceImage deviceId={active.id} className="h-full w-full object-contain" />
                </div>
                <span
                  className="absolute right-0 bottom-0 flex h-6 w-6 items-center justify-center rounded-full border"
                  style={{ backgroundColor: surfaceElevated, borderColor: border, color: textSecondary }}
                >
                  <Maximize2 className="h-3 w-3" />
                </span>
              </button>
            </div>

            <div className="flex items-center justify-between pt-1">
              <span className="text-[13px] font-semibold" style={{ color: textPrimary }}>All registered devices</span>
              <span className="font-mono text-[10.5px]" style={{ color: textMuted }}>3 total</span>
            </div>

            {ORDERED_IDS.map((id) => {
              const dev = devices[id];
              const isSelected = id === selectedId;
              const isPrimary = primaryId === id;
              const a = dev.analytics;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => onSelectDevice(id)}
                  className="w-full rounded-2xl border p-3 text-left transition-all cursor-pointer space-y-2.5"
                  style={{
                    backgroundColor: isSelected ? surfaceElevated : surface,
                    borderColor: isSelected ? dev.accent : dev.connected ? `${dev.accent}88` : border,
                  }}
                >
                  <div className="flex items-center gap-2.5">
                    <div
                      className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl p-1"
                      style={{ backgroundColor: `${dev.accent}${isSelected ? '26' : '14'}` }}
                    >
                      <DeviceImage deviceId={id} className="h-full w-full object-contain" />
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="truncate text-[13px] font-semibold" style={{ color: textPrimary }}>
                        {dev.displayName}
                      </div>
                      <div className="truncate text-[10.5px]" style={{ color: textSecondary }}>
                        {dev.subtitle} · {dev.transport}
                      </div>
                    </div>
                    <div className="text-right font-mono text-[10px] shrink-0">
                      <div style={{ color: dev.connected ? dev.accent : textMuted }} className="font-semibold">
                        {isPrimary ? 'Primary' : dev.connected ? 'Connected' : 'Disconnected'}
                      </div>
                      <div style={{ color: textSecondary }}>
                        {dev.isWired ? 'Wired / N/A' : dev.connected ? `${systemVolume}%` : '--'}
                      </div>
                    </div>
                  </div>

                  {/* Independent Per-Device Analytics Subset */}
                  <div
                    className="grid grid-cols-5 gap-1 rounded-xl px-2 py-1.5 text-center tabular-nums"
                    style={{ backgroundColor: isNightMode ? 'rgba(10,14,21,0.5)' : '#f1f5f9' }}
                  >
                    {[
                      ['Conn', `${a.connectCount}`],
                      ['Drops', `${a.disconnectCount}`],
                      ['Sess', `${a.totalSessionsCount}`],
                      ['1st', formatSec(a.firstSessionDurationSec)],
                      ['24h', formatSec(a.total24hConnectedSec)],
                    ].map(([lbl, val]) => (
                      <div key={lbl}>
                        <div className="text-[11px] font-semibold" style={{ color: textPrimary }}>{val}</div>
                        <div className="font-mono text-[8.5px]" style={{ color: textMuted }}>{lbl}</div>
                      </div>
                    ))}
                  </div>

                  <div className="flex items-center justify-between font-mono text-[9.5px] tabular-nums">
                    <span style={{ color: amber }}>Weak signal: {a.weakSignalDrops}</span>
                    <span style={{ color: coral }}>Sudden: {a.suddenDisconnects}</span>
                    <span style={{ color: textMuted }}>Manual: {a.manualDisconnects}</span>
                  </div>
                </button>
              );
            })}
          </div>

          {/* PAGE 2: TELEMETRY & TIMELY GRAPHS */}
          <div className="w-full shrink-0 max-h-[630px] overflow-y-auto px-4 pb-6 space-y-3">
            <div className="grid grid-cols-2 gap-2.5">
              <div className="rounded-2xl border p-3.5 space-y-2" style={{ backgroundColor: surface, borderColor: border }}>
                <div className="text-[11px] font-medium" style={{ color: textSecondary }}>Media volume</div>
                <div className="flex items-baseline gap-1.5">
                  <span className="font-display text-[22px] font-bold leading-none tabular-nums" style={{ color: active.connected ? textPrimary : textMuted }}>
                    {active.connected ? `${systemVolume}%` : '--'}
                  </span>
                  <span className="font-mono text-[10px]" style={{ color: textMuted }}>
                    {active.connected ? volSteps : 'Disconnected'}
                  </span>
                </div>
                <div className="h-1.5 w-full overflow-hidden rounded-full" style={{ backgroundColor: border }}>
                  <div className="h-full rounded-full transition-all" style={{ width: `${active.connected ? systemVolume : 0}%`, backgroundColor: active.accent }} />
                </div>
                <div className="font-mono text-[10px]" style={{ color: textMuted }}>Stream: {systemVolume}% ({volSteps})</div>
              </div>

              <div className="rounded-2xl border p-3.5 space-y-2" style={{ backgroundColor: surface, borderColor: border }}>
                <div className="text-[11px] font-medium" style={{ color: textSecondary }}>Signal & link</div>
                {active.isWired ? (
                  <>
                    <div className="font-display text-[17px] font-bold text-[#0284C7] dark:text-[#38BDF8]">Wired / N/A</div>
                    <div className="text-[10.5px]" style={{ color: textMuted }}>
                      {active.connected ? 'Direct 3.5mm analog path' : 'Unplugged · Zero RF noise'}
                    </div>
                  </>
                ) : (
                  <>
                    <div className="font-display text-[14.5px] font-bold leading-tight tabular-nums" style={{ color: active.connected ? textPrimary : textMuted }}>
                      {active.connected && active.rssiDbm !== null ? `${active.rssiDbm} dBm (${active.signalLabel})` : '--'}
                    </div>
                    <div className="flex h-4 items-end gap-1">
                      {[6, 9, 12, 15].map((h, i) => (
                        <span
                          key={h}
                          className="w-2.5 rounded-sm"
                          style={{ height: `${h}px`, backgroundColor: active.connected && i < active.signalBars ? active.accent : border }}
                        />
                      ))}
                    </div>
                    <div className="font-mono text-[10px]" style={{ color: textMuted }}>
                      Sample rate: {active.connected ? active.sampleRate : '--'}
                    </div>
                  </>
                )}
              </div>
            </div>

            {/* Real-Time Sunrise / Sunset Solar Arc */}
            <div className="rounded-2xl border p-3.5 space-y-2.5" style={{ backgroundColor: surface, borderColor: border }}>
              <div className="flex items-center justify-between gap-2">
                <span className="text-[13px] font-semibold" style={{ color: textPrimary }}>Solar arc</span>
                <span className="truncate font-mono text-[9.5px]" style={{ color: textSecondary }}>
                  {solar.currentLabel} · {solar.locationLabel}
                </span>
              </div>

              <svg viewBox={`0 0 ${svgW} ${svgH}`} className="h-[80px] w-full">
                <defs>
                  <linearGradient id="solarFill" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor={amber} stopOpacity={solar.isDaytime ? '0.28' : '0.1'} />
                    <stop offset="100%" stopColor={amber} stopOpacity="0" />
                  </linearGradient>
                </defs>
                <line x1={padX} y1={horizonY} x2={svgW - padX} y2={horizonY} stroke={border} strokeWidth="1.2" strokeDasharray="4 4" />
                <line x1={padX + spanW * 0.5} y1={horizonY - 4} x2={padX + spanW * 0.5} y2={horizonY + 5} stroke={border} strokeWidth="1.2" />
                <path d={areaPath} fill="url(#solarFill)" />
                <path d={fullPath} fill="none" stroke={border} strokeWidth="2" strokeLinecap="round" />
                <path d={activePath} fill="none" stroke={amber} strokeWidth="2.8" strokeLinecap="round" />
                <line x1={markerX} y1={markerY} x2={markerX} y2={horizonY} stroke={solar.isDaytime ? amber : '#38BDF8'} strokeWidth="1" strokeDasharray="3 3" opacity="0.6" />
                <circle cx={markerX} cy={markerY} r="9" fill={solar.isDaytime ? amber : '#38BDF8'} fillOpacity="0.22" />
                <circle cx={markerX} cy={markerY} r="4.2" fill={solar.isDaytime ? amber : '#38BDF8'} />
              </svg>

              <div className="flex items-center justify-between text-[10.5px] tabular-nums">
                <div>
                  <div className="text-[9.5px]" style={{ color: textMuted }}>Sunrise</div>
                  <div className="font-semibold" style={{ color: textPrimary }}>{solar.sunriseLabel}</div>
                </div>
                <div className="text-center">
                  <div className="text-[9.5px]" style={{ color: textMuted }}>Solar noon</div>
                  <div className="font-semibold" style={{ color: amber }}>{solar.solarNoonLabel}</div>
                </div>
                <div className="text-right">
                  <div className="text-[9.5px]" style={{ color: textMuted }}>Sunset</div>
                  <div className="font-semibold" style={{ color: textPrimary }}>{solar.sunsetLabel}</div>
                </div>
              </div>

              <div
                className="flex items-center justify-between rounded-xl px-2.5 py-1.5 font-mono text-[10px] tabular-nums"
                style={{ backgroundColor: surfaceElevated }}
              >
                <span style={{ color: textSecondary }}>Elapsed: {solar.elapsedDaylightLabel}</span>
                <span style={{ color: amber }}>Remaining: {solar.remainingDaylightLabel}</span>
              </div>
            </div>

            {/* Real-Time 24-Hour Activity & Volume Graph */}
            <div className="rounded-2xl border p-3.5 space-y-2" style={{ backgroundColor: surface, borderColor: border }}>
              <div className="flex items-center justify-between">
                <span className="text-[13px] font-semibold" style={{ color: textPrimary }}>24-hour activity</span>
                <span className="font-mono text-[10px] tabular-nums" style={{ color: teal }}>Synced {clockLabel}</span>
              </div>

              <svg viewBox={`0 0 ${actW} ${actH}`} className="h-[82px] w-full">
                <line x1="0" y1={actBottom - actUsable * 0.5} x2={actW} y2={actBottom - actUsable * 0.5} stroke={border} strokeWidth="0.9" strokeDasharray="4 4" />
                {hourlyActivity.map((p) => {
                  const ratio = Math.min(1, p.connectedTicks / maxTicks);
                  const bh = p.connectedTicks > 0 ? Math.max(5, ratio * actUsable) : 2.5;
                  const bx = p.hour * colW + colW * 0.2;
                  const bw = colW * 0.6;
                  const fill =
                    p.connectedTicks > 0
                      ? p.accent ?? teal
                      : p.hour === nowHour
                        ? `${teal}66`
                        : `${border}99`;
                  return <rect key={p.hour} x={bx} y={actBottom - bh} width={bw} height={bh} rx="2" fill={fill} />;
                })}
                {volPts && <polyline points={volPts} fill="none" stroke={amber} strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />}
                <line x1={nowX} y1="4" x2={nowX} y2={actBottom} stroke={teal} strokeWidth="1.4" />
                <circle cx={nowX} cy="6" r="3.5" fill={teal} />
              </svg>

              <div className="flex items-center justify-between font-mono text-[9.5px]" style={{ color: textMuted }}>
                <span>00:00</span>
                <span>06:00</span>
                <span>12:00</span>
                <span>18:00</span>
                <span>24:00</span>
              </div>
            </div>
          </div>

          {/* PAGE 3: SYNCED LOGS (48h Auto-Delete) */}
          <div
            className="w-full shrink-0 max-h-[630px] overflow-y-auto px-4 pb-6 space-y-2.5"
            onScroll={handleLogScroll}
          >
            <div className="flex items-center justify-between">
              <div>
                <div className="text-[13px] font-semibold" style={{ color: textPrimary }}>Synced activity log</div>
                <div className="font-mono text-[10px]" style={{ color: textMuted }}>
                  48h auto-delete · {logs.length} kept{purgedCount > 0 ? ` · ${purgedCount} purged` : ''}
                </div>
              </div>
              <button
                type="button"
                onClick={onClearLogs}
                disabled={logs.length === 0}
                className="rounded-lg px-2 py-1 text-[11px] font-medium cursor-pointer disabled:cursor-default"
                style={{ color: logs.length > 0 ? teal : textMuted }}
              >
                Clear
              </button>
            </div>

            <div className="flex gap-1.5 overflow-x-auto pb-0.5">
              {(['All', 'Connections', 'Scans', 'Alerts', 'System'] as LogFilter[]).map((f) => {
                const selected = f === logFilter;
                return (
                  <button
                    key={f}
                    type="button"
                    onClick={() => onFilterLogs(f)}
                    className="whitespace-nowrap shrink-0 rounded-lg border px-2.5 py-1 text-[10.5px] font-medium cursor-pointer"
                    style={{
                      backgroundColor: selected ? teal : surface,
                      borderColor: selected ? teal : border,
                      color: selected ? onTeal : textSecondary,
                    }}
                  >
                    {f}
                  </button>
                );
              })}
            </div>

            {filteredLogs.length === 0 ? (
              <div className="rounded-2xl border px-4 py-6 text-center text-[12px]" style={{ backgroundColor: surface, borderColor: border, color: textMuted }}>
                No events in this filter yet
              </div>
            ) : (
              <div className="space-y-2">
                {filteredLogs.slice(0, 14).map((entry) => {
                  const badgeColor =
                    entry.severity === 'Connected'
                      ? '#22C55E'
                      : entry.severity === 'Disconnected' || entry.severity === 'Unknown'
                        ? coral
                        : entry.severity === 'Scan'
                          ? '#0284C7'
                          : textSecondary;
                  return (
                    <div key={entry.id} className="rounded-2xl border px-3 py-2.5 space-y-1" style={{ backgroundColor: surface, borderColor: border }}>
                      <div className="flex items-center justify-between gap-2">
                        <div className="flex items-center gap-2 min-w-0">
                          <span className="shrink-0 font-mono text-[9.5px] font-semibold" style={{ color: badgeColor }}>
                            {entry.severity}
                          </span>
                          <span className="truncate text-[11px] font-semibold" style={{ color: textPrimary }}>
                            {entry.deviceName}
                          </span>
                        </div>
                        <span className="shrink-0 font-mono text-[9.5px] tabular-nums" style={{ color: textMuted }}>
                          {entry.time}
                        </span>
                      </div>
                      <p className="text-[11px]" style={{ color: textSecondary }}>{entry.detail}</p>
                      {(entry.durationLabel || entry.reasonLabel) && (
                        <div className="flex flex-wrap gap-3 font-mono text-[9.5px]">
                          {entry.durationLabel && <span style={{ color: teal }}>Duration: {entry.durationLabel}</span>}
                          {entry.reasonLabel && <span style={{ color: amber }}>Reason: {entry.reasonLabel}</span>}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* PAGE 4: DIAGNOSTICS & PERMISSIONS */}
          <div className="w-full shrink-0 max-h-[630px] overflow-y-auto px-4 pb-6 space-y-3">
            <div className="text-[13px] font-semibold" style={{ color: textPrimary }}>Diagnostics & permissions</div>

            <div className="rounded-2xl border p-3.5 space-y-2.5" style={{ backgroundColor: surface, borderColor: border }}>
              {[
                ['BLUETOOTH_CONNECT', 'Headset state & audio routing', true],
                ['BLUETOOTH_SCAN (neverForLocation)', 'RSSI & unknown device alerts', true],
                ['POST_NOTIFICATIONS', 'Android 13+ connection alerts', true],
                ['ACCESS_COARSE_LOCATION', 'Fallback coords when absent', false],
              ].map(([name, desc, granted]) => (
                <div key={String(name)} className="flex items-center justify-between gap-2">
                  <div className="min-w-0">
                    <div className="truncate font-mono text-[10.5px] font-semibold" style={{ color: textPrimary }}>{name}</div>
                    <div className="text-[10px]" style={{ color: textMuted }}>{desc}</div>
                  </div>
                  <span className="shrink-0 font-mono text-[10px] font-semibold" style={{ color: granted ? '#22C55E' : amber }}>
                    {granted ? 'Granted' : 'Fallback'}
                  </span>
                </div>
              ))}
            </div>

            <div className="rounded-2xl border p-3.5 space-y-3" style={{ backgroundColor: surface, borderColor: border }}>
              {(
                [
                  ['Auto-scan on launch', autoScanEnabled, onToggleAutoScan],
                  ['Auto-slide sections', autoSlideEnabled, onToggleAutoSlide],
                  ['Night Mode', isNightMode, onToggleNightMode],
                ] as Array<[string, boolean, () => void]>
              ).map(([label, checked, handler]) => (
                <div key={label} className="flex items-center justify-between gap-3">
                  <span className="text-[12px] font-medium" style={{ color: textPrimary }}>{label}</span>
                  <button
                    type="button"
                    onClick={handler}
                    className="rounded-full border px-3 py-1 font-mono text-[10px] font-semibold cursor-pointer"
                    style={{
                      backgroundColor: checked ? teal : surfaceElevated,
                      borderColor: checked ? teal : border,
                      color: checked ? onTeal : textSecondary,
                    }}
                  >
                    {checked ? 'On' : 'Off'}
                  </button>
                </div>
              ))}

              <div className="grid grid-cols-2 gap-2 pt-1">
                <button
                  type="button"
                  onClick={onScan}
                  className="rounded-xl border py-2 text-[11.5px] font-medium cursor-pointer"
                  style={{ backgroundColor: surfaceElevated, borderColor: border, color: textPrimary }}
                >
                  Scan now
                </button>
                <button
                  type="button"
                  onClick={onPurgeOld}
                  className="rounded-xl border py-2 text-[11.5px] font-medium cursor-pointer"
                  style={{ backgroundColor: surfaceElevated, borderColor: border, color: textPrimary }}
                >
                  Prune &gt;48h
                </button>
              </div>
              <div className="font-mono text-[9.5px]" style={{ color: textMuted }}>
                Retention: 48h · {logs.length} active · {purgedCount} purged
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Snackbar Feedback */}
      {snackbar && (
        <div
          className="pointer-events-none absolute right-4 bottom-4 left-4 z-20 rounded-xl border px-3.5 py-2.5 text-[11.5px] shadow-lg"
          style={{ backgroundColor: isNightMode ? '#1f2937' : '#0f172a', borderColor: '#334155', color: '#f8fafc' }}
        >
          {snackbar}
        </div>
      )}

      {/* Floating Pop-Up Overlay with continuous float (-10px..+10px) + 3D tilt + reactive radial glow */}
      {popupDevice && (
        <div className="absolute inset-0 z-30 flex items-end bg-black/65 p-4 backdrop-blur-[2px]" onClick={onClosePopup}>
          <div
            className="w-full rounded-[28px] border px-5 py-6 text-center shadow-2xl"
            style={{ backgroundColor: surfaceElevated, borderColor: `${popupDevice.accent}88` }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="text-[11px] font-semibold" style={{ color: popupDevice.accent }}>
              {popupDevice.connected ? 'Connected' : 'Disconnected'}
            </div>
            <h4 className="mt-1 font-display text-[20px] font-bold" style={{ color: textPrimary }}>
              {popupDevice.displayName}
            </h4>
            <p className="text-[11.5px]" style={{ color: textSecondary }}>
              {popupDevice.subtitle} · {popupDevice.transport}
            </p>

            <div className="relative mx-auto my-5 flex h-[176px] w-full items-center justify-center">
              <div
                className="pointer-events-none absolute bottom-1 h-9 w-44 rounded-full blur-md animate-joybeat-shadow"
                style={{ background: `radial-gradient(ellipse, ${popupDevice.accent}88 0%, rgba(0,0,0,0.55) 62%, transparent 80%)` }}
              />
              <div className="h-[144px] w-[144px] animate-joybeat-popup">
                <DeviceImage deviceId={popupDevice.id} className="h-full w-full object-contain" />
              </div>
            </div>

            <div className="mb-4 grid grid-cols-3 rounded-2xl border py-3 px-2 text-center tabular-nums" style={{ backgroundColor: surface, borderColor: border }}>
              <div>
                <div className="text-[10.5px]" style={{ color: textSecondary }}>Volume</div>
                <div className="mt-0.5 text-[14px] font-semibold" style={{ color: textPrimary }}>
                  {popupDevice.connected ? `${systemVolume}%` : '--'}
                </div>
              </div>
              <div>
                <div className="text-[10.5px]" style={{ color: textSecondary }}>Battery</div>
                <div className="mt-0.5 text-[14px] font-semibold" style={{ color: textPrimary }}>
                  {popupDevice.isWired ? 'N/A' : popupDevice.connected && popupDevice.batteryPercent !== null ? `${popupDevice.batteryPercent}%` : '--'}
                </div>
              </div>
              <div>
                <div className="text-[10.5px]" style={{ color: textSecondary }}>Signal</div>
                <div className="mt-0.5 text-[13px] font-semibold" style={{ color: textPrimary }}>
                  {popupDevice.isWired ? 'Wired / N/A' : popupDevice.connected ? popupDevice.signalLabel : '--'}
                </div>
              </div>
            </div>

            <button
              type="button"
              onClick={onClosePopup}
              className="h-12 w-full rounded-xl text-[13px] font-semibold text-[#06211F] cursor-pointer"
              style={{ backgroundColor: popupDevice.accent }}
            >
              Done
            </button>
          </div>
        </div>
      )}

      {/* Unknown Device Alert Overlay with Radar Pulse & exact message */}
      {unknownAlert && (
        <div className="absolute inset-0 z-40 flex items-center justify-center bg-black/68 p-5 backdrop-blur-[2px]" onClick={onDismissUnknown}>
          <div
            className="w-full rounded-[28px] border px-6 py-7 text-center shadow-2xl space-y-2.5"
            style={{ backgroundColor: surfaceElevated, borderColor: `${coral}aa` }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="relative mx-auto flex h-28 w-28 items-center justify-center">
              <span className="pointer-events-none absolute inset-0 rounded-full border-2 animate-joybeat-unknown-1" style={{ borderColor: coral }} />
              <span className="pointer-events-none absolute inset-0 rounded-full border-2 animate-joybeat-unknown-2" style={{ borderColor: coral }} />
              <span className="pointer-events-none absolute inset-0 rounded-full border-2 animate-joybeat-unknown-3" style={{ borderColor: coral }} />
              <span className="absolute h-14 w-14 rounded-full" style={{ backgroundColor: `${coral}26` }} />
              <Radar className="relative h-8 w-8" style={{ color: coral }} />
            </div>

            <div className="text-[11px] font-semibold" style={{ color: coral }}>
              Unrecognized audio device
            </div>
            <h4 className="font-display text-[21px] font-bold leading-snug" style={{ color: textPrimary }}>
              Srikn, this is not your device
            </h4>
            <p className="font-mono text-[11px]" style={{ color: textSecondary }}>
              {unknownAlert.name} · {unknownAlert.rssiDbm} dBm · {unknownAlert.address}
            </p>
            <button
              type="button"
              onClick={onDismissUnknown}
              className="mt-3 h-11 w-full rounded-xl text-[13px] font-semibold text-white cursor-pointer"
              style={{ backgroundColor: coral }}
            >
              Dismiss alert
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
