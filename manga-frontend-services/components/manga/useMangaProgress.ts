'use client';
import { useEffect, useState } from 'react';
import { getReadingProgress } from '@/lib/api';
import { useAuthStore } from '@/store/authStore';
import { HistoryEntry } from '@/types/reader';

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Saved reading position of the signed-in user for one manga; null for guests or when nothing is saved. */
export function useMangaProgress(mangaId: string): HistoryEntry | null {
  const token = useAuthStore(state => state.token);
  const [progress, setProgress] = useState<{ mangaId: string; value: HistoryEntry | null } | null>(null);
  useEffect(() => {
    if (!token || !UUID.test(mangaId)) return;
    const controller = new AbortController();
    getReadingProgress(mangaId, controller.signal)
      .then(value => { if (!controller.signal.aborted) setProgress({ mangaId, value }); })
      .catch(() => { /* guests / expired sessions simply see no progress */ });
    return () => controller.abort();
  }, [mangaId, token]);
  return token && progress?.mangaId === mangaId ? progress.value : null;
}
