import { useEffect, useMemo, useRef, useState } from 'react';
import JSZip from 'jszip';
import { Download, Loader2, Maximize2, Moon, Radar, RefreshCw, Sun } from 'lucide-react';
import { AndroidCodeExplorer } from './components/AndroidCodeExplorer';
import {
  AndroidPhonePreview,
  HourlyActivityItem,
  LogFilter,
  LogSeverity,
  PhoneSection,
  SimDevice,
  SimLog,
  UnknownAlertData,
  formatSec,
} from './components/AndroidPhonePreview';
import { DeviceId } from './components/DeviceIcons';
import { ANDROID_BINARY_ASSETS, ANDROID_PROJECT_FILES } from './data/androidProjectFiles';
import { computeSolarData } from './utils/solar';

const RETENTION_48H_MS = 48 * 60 * 60 * 1000;
const SECTION_ORDER: PhoneSection[] = ['devices', 'graphs', 'logs', 'diagnostics'];

function timeNow(): string {
  return new Date().toLocaleTimeString('en-GB', { hour12: false });
}

const INITIAL_DEVICES: Record<DeviceId, SimDevice> = {
  zeb_thunder: {
    id: 'zeb_thunder',
    displayName: 'Zebronics Zeb-Thunder',
    shortName: 'Zeb-Thunder',
    subtitle: 'Over-ear wireless headphone',
    transport: 'Bluetooth A2DP',
    isWired: false,
    accent: '#2EC4B6',
    connected: true,
    batteryPercent: 78,
    rssiDbm: -58,
    signalLabel: 'Good',
    signalBars: 3,
    sampleRate: '48 kHz',
    analytics: {
      connectCount: 3,
      disconnectCount: 2,
      totalSessionsCount: 3,
      firstSessionDurationSec: 1840,
      total24hConnectedSec: 5420,
      weakSignalDrops: 1,
      suddenDisconnects: 0,
      manualDisconnects: 1,
    },
  },
  nord_buds_3r: {
    id: 'nord_buds_3r',
    displayName: 'OnePlus Nord Buds 3r',
    shortName: 'Nord Buds 3r',
    subtitle: 'True wireless earbuds',
    transport: 'Bluetooth TWS',
    isWired: false,
    accent: '#22C55E',
    connected: false,
    batteryPercent: null,
    rssiDbm: null,
    signalLabel: '--',
    signalBars: 0,
    sampleRate: '--',
    analytics: {
      connectCount: 2,
      disconnectCount: 2,
      totalSessionsCount: 2,
      firstSessionDurationSec: 960,
      total24hConnectedSec: 2150,
      weakSignalDrops: 0,
      suddenDisconnects: 1,
      manualDisconnects: 1,
    },
  },
  makpower: {
    id: 'makpower',
    displayName: 'Makpower',
    shortName: 'Makpower',
    subtitle: '3.5mm wired earphones',
    transport: '3.5mm Analog',
    isWired: true,
    accent: '#38BDF8',
    connected: false,
    batteryPercent: null,
    rssiDbm: null,
    signalLabel: 'Wired / N/A',
    signalBars: -1,
    sampleRate: '--',
    analytics: {
      connectCount: 1,
      disconnectCount: 1,
      totalSessionsCount: 1,
      firstSessionDurationSec: 1210,
      total24hConnectedSec: 1210,
      weakSignalDrops: 0,
      suddenDisconnects: 1,
      manualDisconnects: 0,
    },
  },
};

function buildInitialHourly(): HourlyActivityItem[] {
  const curHour = new Date().getHours();
  return Array.from({ length: 24 }, (_, hour) => {
    if (hour > curHour) return { hour, connectedTicks: 0, volumePercent: 0 };
    if (hour === curHour) return { hour, connectedTicks: 6, volumePercent: 64, accent: '#2EC4B6' };
    if (hour === Math.max(0, curHour - 1)) return { hour, connectedTicks: 9, volumePercent: 58, accent: '#2EC4B6' };
    if (hour === Math.max(0, curHour - 3)) return { hour, connectedTicks: 5, volumePercent: 72, accent: '#22C55E' };
    if (hour === Math.max(0, curHour - 5)) return { hour, connectedTicks: 3, volumePercent: 50, accent: '#38BDF8' };
    return { hour, connectedTicks: 0, volumePercent: 0 };
  });
}

const ANIMATION_TIMELINE = [
  {
    element: 'Side-slide HorizontalPager',
    duration: '360 ms / 7000 ms',
    easing: 'FastOutSlowInEasing',
    range: '4 pages · auto-pauses on touch, scroll, alert',
    trigger: 'Tab tap, swipe gesture, or Auto-Slide toggle',
  },
  {
    element: 'Hero card artwork',
    duration: '3200 ms',
    easing: 'FastOutSlowInEasing',
    range: 'translationY −4dp..+4dp · rotZ −1.6°..+1.6°',
    trigger: 'Infinite Reverse (Devices section)',
  },
  {
    element: 'Floating overlay artwork',
    duration: '2200 / 3100 / 3600 ms',
    easing: 'FastOutSlowInEasing',
    range: 'translationY −10dp..+10dp · rotZ ±3.2° · rotY ±6°',
    trigger: 'Infinite Reverse while overlay is visible',
  },
  {
    element: 'Overlay radial shadow',
    duration: '2200 ms (synced)',
    easing: 'FastOutSlowInEasing',
    range: 'scale 0.78×..1.06× · alpha 0.22..0.48',
    trigger: 'Derived directly from floatOffsetY',
  },
  {
    element: 'Unknown device radar alert',
    duration: '1500 ms (staggered 500 ms)',
    easing: 'FastOutSlowInEasing',
    range: '3 concentric waves 0.25×..1.0× · alpha 0.65..0',
    trigger: 'Unrecognized BT/audio device detected',
  },
  {
    element: 'Real-time graph ticker',
    duration: 'Every 15 000 ms + ON_RESUME',
    easing: 'Clock-driven step',
    range: 'Solar arc marker + 24h bar + 48h log purge',
    trigger: 'Coroutine ticker & Lifecycle ON_RESUME',
  },
];

export default function App() {
  const [isNightMode, setIsNightMode] = useState<boolean>(() => {
    try {
      const saved = localStorage.getItem('joybeat_night_mode');
      return saved !== null ? saved === 'true' : true;
    } catch {
      return true;
    }
  });

  const [devices, setDevices] = useState<Record<DeviceId, SimDevice>>(INITIAL_DEVICES);
  const [selectedId, setSelectedId] = useState<DeviceId>('zeb_thunder');
  const [section, setSection] = useState<PhoneSection>('devices');
  const [autoSlideEnabled, setAutoSlideEnabled] = useState(true);
  const [autoScanEnabled, setAutoScanEnabled] = useState(true);
  const [logScrollPaused, setLogScrollPaused] = useState(false);
  const [systemVolume, setSystemVolume] = useState(64);
  const [isScanning, setIsScanning] = useState(false);
  const [solarMinutesOverride, setSolarMinutesOverride] = useState<number | undefined>(undefined);
  const [hourlyActivity, setHourlyActivity] = useState<HourlyActivityItem[]>(buildInitialHourly);
  const [clockLabel, setClockLabel] = useState<string>(timeNow);
  const [logFilter, setLogFilter] = useState<LogFilter>('All');
  const [purgedCount, setPurgedCount] = useState(0);
  const [popupId, setPopupId] = useState<DeviceId | null>(null);
  const [unknownAlert, setUnknownAlert] = useState<UnknownAlertData | null>(null);
  const [snackbar, setSnackbar] = useState<string | null>(null);
  const [zipBusy, setZipBusy] = useState(false);
  const nextLogId = useRef(5);
  const snackTimer = useRef<number | null>(null);
  const sessionStarts = useRef<Partial<Record<DeviceId, number>>>({
    zeb_thunder: Date.now() - 420_000,
  });

  const [logs, setLogs] = useState<SimLog[]>([
    {
      id: 4,
      time: timeNow(),
      timestampMs: Date.now(),
      severity: 'Connected',
      deviceName: 'Zebronics Zeb-Thunder',
      detail: 'Session #3 started (-58 dBm · Good)',
    },
    {
      id: 3,
      time: timeNow(),
      timestampMs: Date.now() - 120_000,
      severity: 'Disconnected',
      deviceName: 'OnePlus Nord Buds 3r',
      detail: 'Session ended (16m 0s) · Sudden / Abrupt Disconnect',
      durationLabel: '16m 0s',
      reasonLabel: 'Sudden / Abrupt Disconnect',
    },
    {
      id: 2,
      time: timeNow(),
      timestampMs: Date.now() - 240_000,
      severity: 'Scan',
      deviceName: 'Joybeat System',
      detail: 'Auto-scan: Refreshed connected audio profiles',
    },
    {
      id: 1,
      time: timeNow(),
      timestampMs: Date.now() - 50 * 60 * 60 * 1000, // 50h old sample so 48h auto-delete visibly works
      severity: 'Info',
      deviceName: 'Joybeat System',
      detail: 'Legacy entry scheduled for 48-hour auto-delete',
    },
  ]);

  // Sync Tailwind v4 dark class & persist Night/Day theme
  useEffect(() => {
    document.documentElement.classList.toggle('dark', isNightMode);
    try {
      localStorage.setItem('joybeat_night_mode', String(isNightMode));
    } catch {
      // ignore storage quota errors
    }
  }, [isNightMode]);

  const primaryId: DeviceId | null = useMemo(() => {
    const order: DeviceId[] = ['zeb_thunder', 'nord_buds_3r', 'makpower'];
    return order.find((id) => devices[id].connected) ?? null;
  }, [devices]);

  const autoSlidePausedReason = !autoSlideEnabled
    ? null
    : popupId
      ? 'Paused · Overlay open'
      : unknownAlert
        ? 'Paused · Alert open'
        : logScrollPaused
          ? 'Paused · Scrolling logs'
          : null;

  // Auto-Slide timer mirroring Android LaunchedEffect (pauses on overlay, alert, or log scroll)
  useEffect(() => {
    if (!autoSlideEnabled || autoSlidePausedReason) return;
    const id = window.setInterval(() => {
      setSection((cur) => {
        const idx = SECTION_ORDER.indexOf(cur);
        return SECTION_ORDER[(idx + 1) % SECTION_ORDER.length];
      });
    }, 7000);
    return () => window.clearInterval(id);
  }, [autoSlideEnabled, autoSlidePausedReason]);

  // Real-time 15s clock tick advancing Solar Arc, 24h Activity bars, and 48h log auto-delete
  useEffect(() => {
    const runPurge = () => {
      const cutoff = Date.now() - RETENTION_48H_MS;
      setLogs((prev) => {
        const kept = prev.filter((l) => l.timestampMs >= cutoff);
        const removed = prev.length - kept.length;
        if (removed > 0) setPurgedCount((c) => c + removed);
        return kept;
      });
    };
    runPurge();

    const tick = window.setInterval(() => {
      setClockLabel(timeNow());
      runPurge();
      const curHour = new Date().getHours();
      setHourlyActivity((prev) =>
        prev.map((p) =>
          p.hour === curHour
            ? {
                ...p,
                connectedTicks: p.connectedTicks + (primaryId ? 1 : 0),
                volumePercent: systemVolume,
                accent: primaryId ? devices[primaryId].accent : p.accent,
              }
            : p
        )
      );
    }, 15_000);
    return () => window.clearInterval(tick);
  }, [primaryId, systemVolume, devices]);

  const solar = useMemo(() => computeSolarData(solarMinutesOverride), [solarMinutesOverride]);

  const showToast = (msg: string) => {
    setSnackbar(msg);
    if (snackTimer.current) window.clearTimeout(snackTimer.current);
    snackTimer.current = window.setTimeout(() => setSnackbar(null), 2800);
  };

  const pushLog = (
    severity: LogSeverity,
    deviceName: string,
    detail: string,
    durationLabel?: string,
    reasonLabel?: string
  ) => {
    const entry: SimLog = {
      id: nextLogId.current++,
      time: timeNow(),
      timestampMs: Date.now(),
      severity,
      deviceName,
      detail,
      durationLabel,
      reasonLabel,
    };
    setLogs((prev) => [entry, ...prev].slice(0, 60));
  };

  const handlePurgeOld = () => {
    const cutoff = Date.now() - RETENTION_48H_MS;
    setLogs((prev) => {
      const kept = prev.filter((l) => l.timestampMs >= cutoff);
      const removed = prev.length - kept.length;
      if (removed > 0) {
        setPurgedCount((c) => c + removed);
        showToast(`Purged ${removed} log entries older than 48h`);
      } else {
        showToast('All retained logs are within 48 hours');
      }
      return kept;
    });
  };

  const handleScan = () => {
    if (isScanning) return;
    setIsScanning(true);
    handlePurgeOld();
    pushLog('Scan', 'Joybeat System', 'Manual scan: Scanning nearby audio links & active routes');
    window.setTimeout(() => {
      setIsScanning(false);
      showToast('Refreshed connected audio profiles');
    }, 1400);
  };

  const toggleConnection = (id: DeviceId) => {
    const dev = devices[id];
    const nextConnected = !dev.connected;
    const now = Date.now();

    if (nextConnected) {
      sessionStarts.current[id] = now;
      setDevices((prev) => ({
        ...prev,
        [id]: {
          ...prev[id],
          connected: true,
          batteryPercent: dev.isWired ? null : id === 'zeb_thunder' ? 78 : 92,
          rssiDbm: dev.isWired ? null : id === 'zeb_thunder' ? -58 : -52,
          signalLabel: dev.isWired ? 'Wired / N/A' : id === 'zeb_thunder' ? 'Good' : 'Strong',
          signalBars: dev.isWired ? -1 : id === 'zeb_thunder' ? 3 : 4,
          sampleRate: '48 kHz',
          analytics: {
            ...prev[id].analytics,
            connectCount: prev[id].analytics.connectCount + 1,
            totalSessionsCount: prev[id].analytics.totalSessionsCount + 1,
          },
        },
      }));
      setSelectedId(id);
      setPopupId(id);
      pushLog('Connected', dev.displayName, `Session #${dev.analytics.totalSessionsCount + 1} started (${dev.transport})`);
      showToast(`${dev.displayName} connected`);
    } else {
      const started = sessionStarts.current[id] ?? now - 45_000;
      const elapsedSec = Math.max(1, Math.round((now - started) / 1000));
      delete sessionStarts.current[id];
      const reason = !dev.isWired && dev.rssiDbm !== null && dev.rssiDbm < -75 ? 'Weak Signal / Range Drop' : 'Sudden / Abrupt Disconnect';
      const durText = formatSec(elapsedSec);

      setDevices((prev) => ({
        ...prev,
        [id]: {
          ...prev[id],
          connected: false,
          batteryPercent: null,
          rssiDbm: null,
          signalLabel: dev.isWired ? 'Wired / N/A' : '--',
          signalBars: dev.isWired ? -1 : 0,
          sampleRate: '--',
          analytics: {
            ...prev[id].analytics,
            disconnectCount: prev[id].analytics.disconnectCount + 1,
            firstSessionDurationSec: prev[id].analytics.firstSessionDurationSec ?? elapsedSec,
            total24hConnectedSec: prev[id].analytics.total24hConnectedSec + elapsedSec,
            weakSignalDrops: prev[id].analytics.weakSignalDrops + (reason === 'Weak Signal / Range Drop' ? 1 : 0),
            suddenDisconnects: prev[id].analytics.suddenDisconnects + (reason === 'Sudden / Abrupt Disconnect' ? 1 : 0),
          },
        },
      }));
      if (popupId === id) setPopupId(null);
      pushLog('Disconnected', dev.displayName, `Session ended (${durText}) · ${reason}`, durText, reason);
      showToast(`${dev.displayName} disconnected`);
    }
  };

  const triggerUnknownAlert = () => {
    const sample: UnknownAlertData = {
      name: 'AirPods-Guest-4B',
      address: 'A4:83:E7:29:1C:4B',
      rssiDbm: -61,
    };
    setUnknownAlert(sample);
    pushLog('Unknown', 'Joybeat System', `Srikn, this is not your device (${sample.name} · ${sample.rssiDbm} dBm)`);
  };

  const handleDownloadZip = async () => {
    if (zipBusy) return;
    setZipBusy(true);
    try {
      const zip = new JSZip();
      for (const file of ANDROID_PROJECT_FILES) {
        zip.file(file.path, file.content);
      }
      await Promise.all(
        ANDROID_BINARY_ASSETS.map(async (asset) => {
          const res = await fetch(asset.url);
          if (res.ok) {
            const buf = await res.arrayBuffer();
            zip.file(asset.zipPath, buf);
          }
        })
      );
      const blob = await zip.generateAsync({ type: 'blob' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'joybeat-android-project.zip';
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
      showToast('Downloaded joybeat-android-project.zip');
    } catch {
      showToast('Could not generate ZIP export');
    } finally {
      setZipBusy(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#f2f5f9] text-slate-900 transition-colors dark:bg-[#0a0e14] dark:text-slate-100">
      {/* Top Bar Contract: 3 zones, gap-8, single-line controls */}
      <header className="sticky top-0 z-40 border-b border-slate-200 bg-white/90 backdrop-blur-md dark:border-[#1f2937] dark:bg-[#0a0e14]/90">
        <div className="mx-auto flex max-w-[1280px] items-center justify-between gap-8 px-6 py-4">
          <a href="#preview" className="font-display text-[20px] font-bold tracking-tight whitespace-nowrap shrink-0">
            Joybeat
          </a>

          <nav className="hidden md:flex items-center gap-6 text-[14px] font-medium text-slate-600 dark:text-slate-400">
            <a href="#preview" className="hover:text-slate-900 dark:hover:text-slate-100 transition-colors whitespace-nowrap shrink-0">
              Preview
            </a>
            <a href="#timeline" className="hover:text-slate-900 dark:hover:text-slate-100 transition-colors whitespace-nowrap shrink-0">
              Timeline
            </a>
            <a href="#source" className="hover:text-slate-900 dark:hover:text-slate-100 transition-colors whitespace-nowrap shrink-0">
              Android Code
            </a>
          </nav>

          <button
            type="button"
            onClick={handleDownloadZip}
            disabled={zipBusy}
            className="flex items-center gap-2 rounded-lg bg-[#0D9488] px-4 py-2 text-[13px] font-semibold text-white transition-opacity hover:opacity-90 disabled:opacity-60 whitespace-nowrap shrink-0 cursor-pointer dark:bg-[#2EC4B6] dark:text-[#06211F]"
          >
            {zipBusy ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Download className="h-3.5 w-3.5" />}
            Download ZIP
          </button>
        </div>
      </header>

      <main className="mx-auto max-w-[1280px] px-6 py-10 space-y-16">
        <section id="preview" className="grid items-start gap-12 lg:grid-cols-[420px_1fr]">
          <AndroidPhonePreview
            devices={devices}
            selectedId={selectedId}
            primaryId={primaryId}
            section={section}
            autoSlideEnabled={autoSlideEnabled}
            autoSlidePausedReason={autoSlidePausedReason}
            autoScanEnabled={autoScanEnabled}
            isNightMode={isNightMode}
            systemVolume={systemVolume}
            isScanning={isScanning}
            solar={solar}
            clockLabel={clockLabel}
            hourlyActivity={hourlyActivity}
            logs={logs}
            purgedCount={purgedCount}
            logFilter={logFilter}
            snackbar={snackbar}
            popupId={popupId}
            unknownAlert={unknownAlert}
            onSelectSection={setSection}
            onToggleAutoSlide={() => setAutoSlideEnabled((v) => !v)}
            onToggleAutoScan={() => setAutoScanEnabled((v) => !v)}
            onToggleNightMode={() => setIsNightMode((v) => !v)}
            onSetLogScrollPause={setLogScrollPaused}
            onSelectDevice={setSelectedId}
            onScan={handleScan}
            onPurgeOld={handlePurgeOld}
            onOpenPopup={setPopupId}
            onClosePopup={() => setPopupId(null)}
            onDismissUnknown={() => setUnknownAlert(null)}
            onFilterLogs={setLogFilter}
            onClearLogs={() => {
              setLogs([]);
              showToast('Activity log cleared');
            }}
          />

          <div className="space-y-8 lg:pt-4">
            <div className="space-y-3 max-w-xl">
              <p className="text-[13px] font-medium text-[#0D9488] dark:text-[#2EC4B6]">
                Native Android · Kotlin & Jetpack Compose Material 3
              </p>
              <h1 className="font-display text-[clamp(2rem,3.6vw,3rem)] font-bold leading-[1.08] tracking-tight [text-wrap:balance]">
                Four-section audio companion with live graphs and alerts
              </h1>
              <p className="text-[15px] leading-relaxed text-slate-600 dark:text-slate-400">
                Preserves every section inside a smooth side-slide <span className="font-mono">HorizontalPager</span> with
                Auto-Slide pause logic, independent per-device 24h analytics, Night & Day modes, 48-hour log retention,
                and animated unknown-device radar alerts.
              </p>
              <div className="flex flex-wrap items-center gap-x-3 gap-y-1 pt-1 text-[13px] text-slate-500">
                <span>compileSdk 35</span>
                <span aria-hidden="true">·</span>
                <span>minSdk 26</span>
                <span aria-hidden="true">·</span>
                <span>Gradle 8.9</span>
                <span aria-hidden="true">·</span>
                <span>{ANDROID_PROJECT_FILES.length + ANDROID_BINARY_ASSETS.length} bundled files</span>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 space-y-5 dark:border-[#242f3e] dark:bg-[#121821]">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-[15px] font-semibold">Interactive preview controls</h2>
                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setIsNightMode((v) => !v)}
                    className="flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-[12px] font-medium hover:border-[#0D9488] cursor-pointer whitespace-nowrap dark:border-[#242f3e] dark:bg-[#18202b] dark:hover:border-[#2EC4B6]"
                  >
                    {isNightMode ? <Sun className="h-3.5 w-3.5" /> : <Moon className="h-3.5 w-3.5" />}
                    {isNightMode ? 'Day Mode' : 'Night Mode'}
                  </button>
                  <button
                    type="button"
                    onClick={handleScan}
                    className="flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-[12px] font-medium hover:border-[#0D9488] cursor-pointer whitespace-nowrap dark:border-[#242f3e] dark:bg-[#18202b] dark:hover:border-[#2EC4B6]"
                  >
                    <RefreshCw className={`h-3.5 w-3.5 ${isScanning ? 'animate-spin' : ''}`} />
                    Run scan
                  </button>
                  <button
                    type="button"
                    onClick={() => setPopupId(selectedId)}
                    className="flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-[12px] font-medium hover:border-[#0D9488] cursor-pointer whitespace-nowrap dark:border-[#242f3e] dark:bg-[#18202b] dark:hover:border-[#2EC4B6]"
                  >
                    <Maximize2 className="h-3.5 w-3.5" />
                    Show overlay
                  </button>
                  <button
                    type="button"
                    onClick={triggerUnknownAlert}
                    className="flex items-center gap-1.5 rounded-lg border border-red-200 bg-red-50 px-3 py-1.5 text-[12px] font-medium text-red-700 hover:border-red-400 cursor-pointer whitespace-nowrap dark:border-red-500/40 dark:bg-red-500/10 dark:text-red-300"
                  >
                    <Radar className="h-3.5 w-3.5" />
                    Unknown alert
                  </button>
                </div>
              </div>

              <div className="divide-y divide-slate-200 border-t border-slate-200 dark:divide-[#242f3e] dark:border-[#242f3e]">
                {(['zeb_thunder', 'nord_buds_3r', 'makpower'] as DeviceId[]).map((id) => {
                  const dev = devices[id];
                  return (
                    <div key={id} className="flex items-center justify-between gap-4 py-3">
                      <div>
                        <div className="text-[13.5px] font-medium">{dev.displayName}</div>
                        <div className="text-[12px] text-slate-500">
                          {dev.transport} · {dev.analytics.totalSessionsCount} sessions · {formatSec(dev.analytics.total24hConnectedSec)} today
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => toggleConnection(id)}
                        className={`rounded-lg border px-3.5 py-1.5 text-[12px] font-medium transition-colors cursor-pointer whitespace-nowrap shrink-0 ${
                          dev.connected
                            ? 'border-[#0D9488] bg-[#0D9488]/10 text-[#0D9488] dark:border-[#2EC4B6] dark:bg-[#2EC4B6]/15 dark:text-[#2EC4B6]'
                            : 'border-slate-300 bg-slate-50 text-slate-700 dark:border-[#283242] dark:bg-[#18202b] dark:text-slate-300'
                        }`}
                      >
                        {dev.connected ? 'Disconnect' : 'Connect'}
                      </button>
                    </div>
                  );
                })}
              </div>

              <div className="grid gap-4 pt-1 sm:grid-cols-2">
                <label className="block space-y-2">
                  <div className="flex items-center justify-between text-[12px]">
                    <span className="text-slate-600 dark:text-slate-400">System media volume</span>
                    <span className="font-mono tabular-nums">{systemVolume}%</span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={100}
                    value={systemVolume}
                    onChange={(e) => setSystemVolume(Number(e.target.value))}
                    className="w-full accent-[#0D9488] dark:accent-[#2EC4B6]"
                  />
                </label>

                <label className="block space-y-2">
                  <div className="flex items-center justify-between text-[12px]">
                    <span className="text-slate-600 dark:text-slate-400">Solar arc time marker</span>
                    <span className="font-mono tabular-nums">{solar.currentLabel}</span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={1439}
                    value={solar.currentMinutes}
                    onChange={(e) => setSolarMinutesOverride(Number(e.target.value))}
                    className="w-full accent-[#D97706] dark:accent-[#F59E0B]"
                  />
                </label>
              </div>
            </div>
          </div>
        </section>

        {/* Animation & Real-Time Tick Timeline */}
        <section id="timeline" className="space-y-4">
          <div className="space-y-1">
            <h2 className="font-display text-[24px] font-bold tracking-tight">Animation & real-time tick breakdown</h2>
            <p className="text-[14px] text-slate-600 dark:text-slate-400">
              Exact timings used by the Compose pager, floating overlay, unknown-device radar, and 15-second graph ticker.
            </p>
          </div>

          <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white dark:border-[#242f3e] dark:bg-[#121821]">
            <table className="w-full min-w-[700px] border-collapse text-left text-[13px]">
              <thead>
                <tr className="border-b border-slate-200 text-[12px] text-slate-500 dark:border-[#242f3e] dark:text-slate-400">
                  <th className="px-4 py-3 font-medium">Element</th>
                  <th className="px-4 py-3 font-medium">Duration</th>
                  <th className="px-4 py-3 font-medium">Easing</th>
                  <th className="px-4 py-3 font-medium">Transform / Range</th>
                  <th className="px-4 py-3 font-medium">Trigger</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 dark:divide-[#1f2937]">
                {ANIMATION_TIMELINE.map((row) => (
                  <tr key={row.element}>
                    <td className="px-4 py-3 font-medium whitespace-nowrap">{row.element}</td>
                    <td className="px-4 py-3 font-mono text-[12px] tabular-nums whitespace-nowrap">{row.duration}</td>
                    <td className="px-4 py-3 font-mono text-[12px] whitespace-nowrap">{row.easing}</td>
                    <td className="px-4 py-3 font-mono text-[12px] text-slate-600 dark:text-slate-300">{row.range}</td>
                    <td className="px-4 py-3 text-slate-600 dark:text-slate-400">{row.trigger}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        {/* Full Android Source Explorer */}
        <section id="source" className="space-y-4">
          <div className="space-y-1">
            <h2 className="font-display text-[24px] font-bold tracking-tight">Android project source</h2>
            <p className="text-[14px] text-slate-600 dark:text-slate-400">
              Browse all {ANDROID_PROJECT_FILES.length} source, Gradle, manifest, and vector files or download the complete ZIP with PNG drawables.
            </p>
          </div>
          <AndroidCodeExplorer />
        </section>
      </main>
    </div>
  );
}
