'use client';
import { useCallback, useSyncExternalStore } from 'react';

export type ReadingMode = 'VERTICAL' | 'PAGED';
export type ReaderWidth = 'NORMAL' | 'WIDE' | 'FULL';

export interface ReaderSettings {
  readingMode: ReadingMode;
  readerWidth: ReaderWidth;
  pageGap: boolean;
}

export const DEFAULT_READER_SETTINGS: ReaderSettings = { readingMode: 'VERTICAL', readerWidth: 'NORMAL', pageGap: true };

export const READER_WIDTH_CLASS: Record<ReaderWidth, string> = {
  NORMAL: 'max-w-3xl',
  WIDE: 'max-w-5xl',
  FULL: 'max-w-none',
};

const STORAGE_KEY = 'reader-settings';
const listeners = new Set<() => void>();
let cachedRaw: string | null | undefined;
let cached: ReaderSettings = DEFAULT_READER_SETTINGS;

function parse(raw: string | null): ReaderSettings {
  if (!raw) return DEFAULT_READER_SETTINGS;
  try {
    const value = JSON.parse(raw) as Partial<ReaderSettings>;
    return {
      readingMode: value.readingMode === 'PAGED' ? 'PAGED' : 'VERTICAL',
      readerWidth: value.readerWidth === 'WIDE' || value.readerWidth === 'FULL' ? value.readerWidth : 'NORMAL',
      pageGap: value.pageGap !== false,
    };
  } catch {
    return DEFAULT_READER_SETTINGS;
  }
}

function readSnapshot(): ReaderSettings {
  let raw: string | null = null;
  try { raw = window.localStorage.getItem(STORAGE_KEY); } catch { /* storage blocked */ }
  // Cache by raw string so useSyncExternalStore receives a stable object between renders.
  if (raw !== cachedRaw) { cachedRaw = raw; cached = parse(raw); }
  return cached;
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  const onStorage = (event: StorageEvent) => { if (event.key === STORAGE_KEY) listener(); };
  window.addEventListener('storage', onStorage);
  return () => { listeners.delete(listener); window.removeEventListener('storage', onStorage); };
}

/** Reader preferences persisted in localStorage and shared by every reader component on the page. */
export function useReaderSettings(): [ReaderSettings, (patch: Partial<ReaderSettings>) => void] {
  const settings = useSyncExternalStore(subscribe, readSnapshot, () => DEFAULT_READER_SETTINGS);
  const update = useCallback((patch: Partial<ReaderSettings>) => {
    const next = { ...readSnapshot(), ...patch };
    try { window.localStorage.setItem(STORAGE_KEY, JSON.stringify(next)); } catch { /* storage blocked */ }
    listeners.forEach(listener => listener());
  }, []);
  return [settings, update];
}
