'use client';
import { useCallback, useEffect, useRef, useState } from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { ReaderCanvas, preloadImage } from './ReaderCanvas';
import { getDemoProgress, saveDemoProgress, getReadingProgress, saveReadingProgress, fetchReaderChapter, ReaderApiError } from '@/lib/api';
import { useReaderSettings } from '@/lib/readerSettings';
import { ChapterNavItem, ReaderChapter, ReadingProgress } from '@/types/reader';

function hasQueryFlag(flag: string) {
  return typeof window !== 'undefined' && new URLSearchParams(window.location.search).has(flag);
}

export function DemoProgressReader({ chapter, demo = true, prevChapter = null, nextChapter = null, keyboardEnabled = true }: {
  chapter: ReaderChapter;
  demo?: boolean;
  prevChapter?: ChapterNavItem | null;
  nextChapter?: ChapterNavItem | null;
  keyboardEnabled?: boolean;
}) {
  const router = useRouter();
  const [settings] = useReaderSettings();
  const [canSave, setCanSave] = useState(false);
  const [initial, setInitial] = useState<number | null>(null);
  const [current, setCurrent] = useState(1);
  const [saved, setSaved] = useState<ReadingProgress | null>(null);
  const [status, setStatus] = useState('Đang tải vị trí đã lưu…');
  const [needsRetry, setNeedsRetry] = useState(false);
  const [needsLogin, setNeedsLogin] = useState(false);
  const [loadAttempt, setLoadAttempt] = useState(0);
  const [saveAttempt, setSaveAttempt] = useState(0);
  // Test tools (auto scroll) are only shown on the demo chapter or with ?debug in the URL.
  const [showTestTools] = useState(() => demo || hasQueryFlag('debug'));
  const [autoScroll, setAutoScroll] = useState(() => hasQueryFlag('autoplay'));
  const latest = useRef(1);
  const queue = useRef<Promise<unknown>>(Promise.resolve());
  const active = useRef(true);
  const prefetched = useRef<string | null>(null);
  // Last position the server confirmed; anything newer is flushed when the reader is left.
  const lastConfirmed = useRef<{ chapterId: string; lastPage: number } | null>(null);

  useEffect(() => {
    if (!autoScroll) return;
    const interval = setInterval(() => {
      window.scrollBy({ top: 400, behavior: 'smooth' });
      if (window.innerHeight + window.scrollY >= document.body.offsetHeight - 100) {
        setAutoScroll(false);
      }
    }, 1000);
    return () => clearInterval(interval);
  }, [autoScroll]);
  useEffect(() => {
    active.current = true;
    const controller = new AbortController();
    (demo ? getDemoProgress : getReadingProgress)(chapter.mangaId, controller.signal).then(progress => {
      if (controller.signal.aborted) return;
      const safeTotal = Math.max(1, chapter.totalPages);
      const page = progress?.chapterId === chapter.chapterId ? Math.max(1, Math.min(progress.lastPage, safeTotal)) : 1;
      latest.current = page;
      setCanSave(true); setNeedsRetry(false); setNeedsLogin(false);
      setCurrent(page); setInitial(page); setSaved(progress);
      lastConfirmed.current = progress ? { chapterId: progress.chapterId, lastPage: progress.lastPage } : null;
      setStatus(progress?.chapterId === chapter.chapterId && page > 1 ? 'Đã khôi phục vị trí đọc.' : 'Tiến độ sẽ được lưu tự động.');
    }).catch(err => {
      if (controller.signal.aborted) return;
      setCanSave(false);
      setInitial(1);
      if (err instanceof ReaderApiError && (err.status === 401 || err.status === 403)) {
        setNeedsLogin(err.status === 401);
        setStatus(err.status === 401 ? 'Đăng nhập để lưu tiến độ đọc.' : err.message);
      } else {
        setNeedsRetry(true);
        setStatus('Chưa đồng bộ được tiến độ đọc.');
      }
    });
    return () => { active.current = false; controller.abort(); };
  }, [chapter, loadAttempt, demo]);
  const onPageChange = useCallback((page: number) => { latest.current = page; setCurrent(page); }, []);
  useEffect(() => {
    if (!canSave || initial === null || (saved?.lastPage === current && saved.chapterId === chapter.chapterId)) return;
    const timer = setTimeout(() => {
      // Serialize saves so a slow old response cannot overwrite a newer page.
      queue.current = queue.current.catch(() => undefined).then(async () => {
        if (!active.current || latest.current !== current) return;
        setStatus('Đang lưu…');
        try {
          const progress = await (demo ? saveDemoProgress : saveReadingProgress)(chapter.mangaId, chapter.chapterId, current);
          lastConfirmed.current = { chapterId: chapter.chapterId, lastPage: current };
          if (active.current && latest.current === current) { setSaved(progress); setNeedsRetry(false); setStatus('Đã lưu tiến độ.'); }
        } catch { if (active.current && latest.current === current) { setNeedsRetry(true); setStatus('Lưu thất bại. Bấm thử lại hoặc tiếp tục đọc.'); } }
      });
    }, 800);
    return () => clearTimeout(timer);
  }, [chapter, current, initial, saved, saveAttempt, demo, canSave]);

  // Saving is debounced and each request can take seconds, so closing the tab or switching chapter
  // right after turning a page would lose it. Flush the latest page with a keepalive request instead.
  useEffect(() => {
    if (!canSave) return;
    const flush = () => {
      // An in-flight normal request is cancelled when the page unloads, so resend unless confirmed.
      const confirmed = lastConfirmed.current;
      if (confirmed?.chapterId === chapter.chapterId && confirmed.lastPage === latest.current) return;
      (demo ? saveDemoProgress : saveReadingProgress)(chapter.mangaId, chapter.chapterId, latest.current, true).catch(() => undefined);
    };
    window.addEventListener('pagehide', flush);
    return () => { window.removeEventListener('pagehide', flush); flush(); };
  }, [canSave, chapter, demo]);

  // Once the reader is ~70% through, preload the next chapter's first pages.
  useEffect(() => {
    if (!nextChapter || prefetched.current === nextChapter.id || chapter.totalPages <= 0 || current / chapter.totalPages < 0.7) return;
    prefetched.current = nextChapter.id;
    fetchReaderChapter(nextChapter.id)
      .then(next => next.pages.slice(0, 3).forEach(page => preloadImage(page.imageUrl)))
      .catch(() => { prefetched.current = null; });
  }, [current, chapter.totalPages, nextChapter]);

  const goPrev = useCallback(() => { if (prevChapter) router.push('/chapter/' + prevChapter.id); }, [prevChapter, router]);
  const goNext = useCallback(() => { if (nextChapter) router.push('/chapter/' + nextChapter.id); }, [nextChapter, router]);
  const percent = chapter.totalPages > 0 ? Math.min(100, (current / chapter.totalPages) * 100) : 0;
  const atEnd = settings.readingMode === 'VERTICAL' || chapter.totalPages <= 0 || current >= chapter.totalPages;

  return <>
    <div className="fixed inset-x-0 top-0 z-[60] h-1 bg-gray-800/60" role="progressbar" aria-label="Tiến độ đọc chương" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(percent)}>
      <div className="h-full bg-violet-500 transition-[width] duration-300" style={{ width: percent + '%' }} />
    </div>
    <div className="mx-auto max-w-4xl px-4 py-2 text-sm text-gray-300" aria-live="polite">
      {demo && <p className="text-amber-300">Tiến độ demo theo phiên trình duyệt — chưa lưu vào tài khoản.</p>}
      <p>
        Trang {current}/{chapter.totalPages} · {percent.toFixed(0)}% · {status}
        {needsLogin && <> <Link href="/login" className="text-violet-300 underline-offset-2 hover:underline">Đăng nhập</Link></>}
      </p>
      <div className="flex flex-wrap gap-2">
        {needsRetry && <button className="mt-2 rounded bg-gray-700 px-3 py-1 hover:bg-gray-600 transition" onClick={() => !canSave || initial === null ? setLoadAttempt(n => n + 1) : setSaveAttempt(n => n + 1)}>Thử lại tiến độ</button>}
        {showTestTools && <button
          className={`mt-2 rounded px-3 py-1 font-medium transition ${autoScroll ? 'bg-amber-600 hover:bg-amber-700 text-white' : 'bg-indigo-600 hover:bg-indigo-700 text-white'}`}
          onClick={() => setAutoScroll(prev => !prev)}
        >
          {autoScroll ? '⏸ Tạm dừng tự động cuộn' : '▶ Tự động cuộn đọc test'}
        </button>}
      </div>
    </div>
    {initial !== null && <ReaderCanvas
      pages={chapter.pages}
      currentPage={current}
      onPageChange={onPageChange}
      onPrevChapter={prevChapter ? goPrev : undefined}
      onNextChapter={nextChapter ? goNext : undefined}
      keyboardEnabled={keyboardEnabled}
    />}
    {initial !== null && atEnd && <section className="mx-auto my-6 max-w-3xl rounded-xl border border-gray-800 bg-[#16161a] p-6 text-center" aria-label="Kết thúc chương">
      <p className="text-lg font-semibold text-white">Hết chương {chapter.chapterNumber}</p>
      <p className="mt-1 text-sm text-gray-400">{nextChapter ? 'Chương ' + nextChapter.chapterNumber + (nextChapter.title ? ' — ' + nextChapter.title : '') + ' đang chờ bạn.' : 'Bạn đã đọc đến chương mới nhất. Theo dõi truyện để nhận thông báo khi có chương mới.'}</p>
      <div className="mt-4 flex flex-wrap justify-center gap-3">
        {prevChapter && <Link href={'/chapter/' + prevChapter.id} className="rounded-lg bg-gray-700 px-4 py-2 transition hover:bg-gray-600">← Chương {prevChapter.chapterNumber}</Link>}
        <Link href={'/manga/' + chapter.mangaId} className="rounded-lg bg-white/5 px-4 py-2 transition hover:bg-white/10">Danh sách chương</Link>
        {nextChapter && <Link href={'/chapter/' + nextChapter.id} className="rounded-lg bg-violet-600 px-4 py-2 font-medium text-white transition hover:bg-violet-500">Chương {nextChapter.chapterNumber} →</Link>}
      </div>
    </section>}
  </>;
}
