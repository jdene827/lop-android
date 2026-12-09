export function isKorea(lat: number, lng: number): boolean {
  return lat >= 32.9 && lat <= 38.7 && lng >= 124.4 && lng <= 132.1;
}

export function getMapProviderType(lat: number | null, lng: number | null, locale: string): 'NAVER' | 'GOOGLE' {
  if (!locale.toLowerCase().startsWith('ko')) return 'GOOGLE';
  if (lat !== null && lng !== null) {
    return isKorea(lat, lng) ? 'NAVER' : 'GOOGLE';
  }
  return 'NAVER';
}
