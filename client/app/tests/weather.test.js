import { afterEach, describe, expect, it, vi } from 'vitest';
import { geocodeLocation, fetchDailyForecast, weatherIconName, WEATHER_FORECAST_DAYS } from '@/services/weather.js';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('weatherIconName', () => {
  it('主要な WMO コードをアイコン名へ対応付ける', () => {
    expect(weatherIconName(0)).toBe('IconSun');
    expect(weatherIconName(1)).toBe('IconCloudSun');
    expect(weatherIconName(2)).toBe('IconCloudSun');
    expect(weatherIconName(3)).toBe('IconCloud');
    expect(weatherIconName(45)).toBe('IconSmog');
    expect(weatherIconName(48)).toBe('IconSmog');
    expect(weatherIconName(61)).toBe('IconCloudRain');
    expect(weatherIconName(80)).toBe('IconCloudRain');
    expect(weatherIconName(65)).toBe('IconCloudShowersHeavy');
    expect(weatherIconName(81)).toBe('IconCloudShowersHeavy');
    expect(weatherIconName(71)).toBe('IconSnowflake');
    expect(weatherIconName(85)).toBe('IconSnowflake');
    expect(weatherIconName(95)).toBe('IconCloudBolt');
    expect(weatherIconName(99)).toBe('IconCloudBolt');
  });
});

describe('geocodeLocation', () => {
  it('地名を座標へ解決してラベルを付ける', async () => {
    const fetchMock = vi.fn(async () => ({
      ok: true,
      json: async () => ({ results: [{ name: '港区', admin1: '東京都', country: '日本', latitude: 35.65, longitude: 139.73 }] }),
    }));
    vi.stubGlobal('fetch', fetchMock);

    const result = await geocodeLocation('東京都港区');
    expect(result).toEqual({ latitude: 35.65, longitude: 139.73, label: '港区 東京都 日本' });
    const url = fetchMock.mock.calls[0][0];
    expect(url).toContain('name=%E6%9D%B1%E4%BA%AC%E9%83%BD%E6%B8%AF%E5%8C%BA');
    expect(url).toContain('language=ja');
  });

  it('空文字・結果なし・HTTP エラーでは null を返す', async () => {
    expect(await geocodeLocation('   ')).toBeNull();
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({ ok: true, json: async () => ({ results: [] }) })),
    );
    expect(await geocodeLocation('不明な場所')).toBeNull();
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({ ok: false, status: 500 })),
    );
    expect(await geocodeLocation('東京都港区')).toBeNull();
  });
});

describe('fetchDailyForecast', () => {
  it('日別予報を日付キーのマップに変換し、気温を丸める', async () => {
    const fetchMock = vi.fn(async () => ({
      ok: true,
      json: async () => ({
        daily: {
          time: ['2026-12-12', '2026-12-13'],
          weather_code: [0, 61],
          temperature_2m_max: [12.6, 9.4],
          temperature_2m_min: [4.2, 1.8],
        },
      }),
    }));
    vi.stubGlobal('fetch', fetchMock);

    const days = await fetchDailyForecast(35.65, 139.73);
    expect(days['2026-12-12']).toEqual({ code: 0, max: 13, min: 4 });
    expect(days['2026-12-13']).toEqual({ code: 61, max: 9, min: 2 });
    const url = fetchMock.mock.calls[0][0];
    expect(url).toContain(`forecast_days=${WEATHER_FORECAST_DAYS}`);
    expect(url).toContain('weather_code');
    expect(url).toContain('Asia%2FTokyo');
  });

  it('HTTP エラーでは例外を投げる', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({ ok: false, status: 429 })),
    );
    await expect(fetchDailyForecast(35.65, 139.73)).rejects.toThrow('429');
  });
});
