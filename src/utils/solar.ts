export interface SolarData {
  sunriseMinutes: number;
  sunsetMinutes: number;
  noonMinutes: number;
  currentMinutes: number;
  sunriseLabel: string;
  sunsetLabel: string;
  solarNoonLabel: string;
  currentLabel: string;
  dayProgress: number;
  isDaytime: boolean;
  daylightDurationLabel: string;
  elapsedDaylightLabel: string;
  remainingDaylightLabel: string;
  locationLabel: string;
}

const DEFAULT_LAT = 28.6139;
const DEFAULT_LNG = 77.209;
const DEFAULT_LABEL = 'New Delhi (default)';

function degToRad(deg: number): number {
  return (deg * Math.PI) / 180;
}

function radToDeg(rad: number): number {
  return (rad * 180) / Math.PI;
}

function wrapDeg(deg: number): number {
  let d = deg % 360;
  if (d < 0) d += 360;
  return d;
}

function calcEventUtcHours(date: Date, lat: number, lng: number, isSunrise: boolean): number {
  const start = new Date(date.getFullYear(), 0, 0);
  const dayOfYear = Math.floor((date.getTime() - start.getTime()) / 86_400_000);
  const lngHour = lng / 15;
  const t = isSunrise ? dayOfYear + (6 - lngHour) / 24 : dayOfYear + (18 - lngHour) / 24;

  const meanAnomaly = 0.9856 * t - 3.289;
  let trueLong =
    meanAnomaly +
    1.916 * Math.sin(degToRad(meanAnomaly)) +
    0.02 * Math.sin(degToRad(2 * meanAnomaly)) +
    282.634;
  trueLong = wrapDeg(trueLong);

  let ra = radToDeg(Math.atan(0.91764 * Math.tan(degToRad(trueLong))));
  ra = wrapDeg(ra);
  const lQuad = Math.floor(trueLong / 90) * 90;
  const raQuad = Math.floor(ra / 90) * 90;
  ra = (ra + (lQuad - raQuad)) / 15;

  const sinDec = 0.39782 * Math.sin(degToRad(trueLong));
  const cosDec = Math.cos(Math.asin(sinDec));
  const cosH =
    (Math.cos(degToRad(90.8333)) - sinDec * Math.sin(degToRad(lat))) /
    (cosDec * Math.cos(degToRad(lat)));
  const clamped = Math.max(-1, Math.min(1, cosH));

  const localHourAngle = isSunrise
    ? (360 - radToDeg(Math.acos(clamped))) / 15
    : radToDeg(Math.acos(clamped)) / 15;

  const localMeanTime = localHourAngle + ra - 0.06571 * t - 6.622;
  let utcTime = localMeanTime - lngHour;
  while (utcTime < 0) utcTime += 24;
  while (utcTime >= 24) utcTime -= 24;
  return utcTime;
}

function formatMinutes(totalMinutes: number): string {
  const m = ((Math.round(totalMinutes) % 1440) + 1440) % 1440;
  const h24 = Math.floor(m / 60);
  const min = m % 60;
  const suffix = h24 >= 12 ? 'PM' : 'AM';
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  return `${String(h12).padStart(2, '0')}:${String(min).padStart(2, '0')} ${suffix}`;
}

function formatHm(totalMinutes: number): string {
  const m = Math.max(0, Math.round(totalMinutes));
  return `${Math.floor(m / 60)}h ${m % 60}m`;
}

export function computeSolarData(overrideMinutes?: number): SolarData {
  const now = new Date();
  const tzOffsetHours = -now.getTimezoneOffset() / 60;
  const riseUtc = calcEventUtcHours(now, DEFAULT_LAT, DEFAULT_LNG, true);
  const setUtc = calcEventUtcHours(now, DEFAULT_LAT, DEFAULT_LNG, false);

  const sunriseMinutes = (((Math.round((riseUtc + tzOffsetHours) * 60)) % 1440) + 1440) % 1440;
  const sunsetMinutes = (((Math.round((setUtc + tzOffsetHours) * 60)) % 1440) + 1440) % 1440;
  const currentMinutes =
    overrideMinutes !== undefined
      ? Math.max(0, Math.min(1439, Math.round(overrideMinutes)))
      : now.getHours() * 60 + now.getMinutes();

  const daylightMinutes =
    sunsetMinutes >= sunriseMinutes
      ? sunsetMinutes - sunriseMinutes
      : 1440 - sunriseMinutes + sunsetMinutes;
  const noonMinutes = (sunriseMinutes + Math.floor(daylightMinutes / 2)) % 1440;

  const isDaytime = currentMinutes >= sunriseMinutes && currentMinutes <= sunsetMinutes;
  const elapsedMinutes =
    currentMinutes < sunriseMinutes
      ? 0
      : currentMinutes > sunsetMinutes
        ? daylightMinutes
        : currentMinutes - sunriseMinutes;
  const remainingMinutes = Math.max(0, daylightMinutes - elapsedMinutes);
  const rawProgress = daylightMinutes > 0 ? elapsedMinutes / daylightMinutes : 0.5;

  return {
    sunriseMinutes,
    sunsetMinutes,
    noonMinutes,
    currentMinutes,
    sunriseLabel: formatMinutes(sunriseMinutes),
    sunsetLabel: formatMinutes(sunsetMinutes),
    solarNoonLabel: formatMinutes(noonMinutes),
    currentLabel: formatMinutes(currentMinutes),
    dayProgress: Math.max(0, Math.min(1, rawProgress)),
    isDaytime,
    daylightDurationLabel: formatHm(daylightMinutes),
    elapsedDaylightLabel: formatHm(elapsedMinutes),
    remainingDaylightLabel: formatHm(remainingMinutes),
    locationLabel: DEFAULT_LABEL,
  };
}
