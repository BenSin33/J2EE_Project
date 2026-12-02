'use client';
import { useCallback, useEffect, useRef, useState, type MouseEvent } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { ReaderPage } from '@/types/reader';
import { READER_WIDTH_CLASS, useReaderSettings } from '@/lib/readerSettings';

function PageImage({ page, eager }: { page: ReaderPage; eager: boolean }) {
  const [failed, setFailed] = useState(false);
  const [loaded, setLoaded] = useState(false);
  const [attempt, setAttempt] = useState(0);
  // Until the image arrives, reserve space from the page's declared size. Without it every unloaded
  // page is 0px tall, the pages pile up at the top and the scroll observer reports the wrong page.
  const placeholder = !failed && !loaded && page.width > 0 && page.height > 0
    ? { aspectRatio: `${page.width} / ${page.height}` } : undefined;
  return <div
    data-reader-page={page.pageNumber}
    className="relative w-full bg-[#16161a] rounded-lg overflow-hidden"
    style={failed ? { minHeight: '420px' } : placeholder}
  >
    {failed ? <div className="flex min-h-[420px] flex-col items-center justify-center gap-3 p-6 text-center border border-gray-800/60 rounded-lg" role="alert">
      <p className="font-semibold text-gray-200">Không tải được ảnh trang {page.pageNumber}.</p>
      {page.imageUrl.includes('uploads.mangadex.org') && (
        <p className="max-w-md text-xs text-gray-400 leading-relaxed">
          Máy chủ <code className="text-amber-300">uploads.mangadex.org</code> hiện đang bật cổng xác thực chống Bot (<code className="text-amber-300">POWBlock</code>) trả về HTML thay vì ảnh trực tiếp nên trình duyệt chặn bằng <code className="text-rose-400">ERR_BLOCKED_BY_ORB</code>.
        </p>
      )}
      <div className="flex flex-wrap items-center justify-center gap-2 mt-1">
        <button className="rounded-lg bg-gray-700 hover:bg-gray-600 px-4 py-2 text-xs font-medium transition cursor-pointer" onClick={() => { setFailed(false); setLoaded(false); setAttempt(a => a + 1); }}>Thử lại ảnh</button>
        <a href={page.imageUrl} target="_blank" rel="noopener noreferrer" className="rounded-lg bg-purple-600/20 border border-purple-500/40 hover:bg-purple-600/30 text-purple-300 px-4 py-2 text-xs font-medium transition">
          Mở link ảnh gốc ↗
        </a>
      </div>
    </div> : (
      // eslint-disable-next-line @next/next/no-img-element
      <img
        key={attempt}
        src={page.imageUrl}
        alt={'Trang ' + page.pageNumber}
        loading={eager ? 'eager' : 'lazy'}
        referrerPolicy="no-referrer"
        onLoad={() => setLoaded(true)}
        onError={() => setFailed(true)}
        className="mx-auto block h-auto w-full object-contain"
      />
    )}
  </div>;
}

/** Ignore shortcuts while the user types (e.g. in the comment box) or holds a modifier key. */
function isTypingTarget(event: KeyboardEvent) {
  if (event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return true;
  const target = event.target as HTMLElement | null;
  return !!target && (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName));
}

export function preloadImage(url: string) {
  const image = new Image();
  image.referrerPolicy = 'no-referrer';
  image.src = url;
}

interface ModeProps {
  pages: ReaderPage[];
  startPage: number;
  widthClass: string;
  pageGap: boolean;
  keyboardEnabled: boolean;
  onPageChange?: (page: number) => void;
  onPrevChapter?: () => void;
  onNextChapter?: () => void;
}

function VerticalReader({ pages, startPage, widthClass, pageGap, keyboardEnabled, onPageChange, onPrevChapter, onNextChapter }: ModeProps) {
  const container = useRef<HTMLDivElement>(null);
  // Only scroll to the restored page once, when this mode mounts.
  const [initialPage] = useState(startPage);
  useEffect(() => {
    const element = container.current;
    if (!element) return;
    const nodes = Array.from(element.querySelectorAll<HTMLElement>('[data-reader-page]'));
    const target = nodes.find(node => Number(node.dataset.readerPage) === initialPage);
    if (initialPage > 1) target?.scrollIntoView({ block: 'start', behavior: 'instant' });
    const observer = new IntersectionObserver(entries => {
      const visible = entries.filter(entry => entry.isIntersecting);
      if (visible.length) onPageChange?.(Number((visible[0].target as HTMLElement).dataset.readerPage));
    }, { rootMargin: '-40% 0px -50% 0px', threshold: 0 });
    nodes.forEach(node => observer.observe(node));
    return () => observer.disconnect();
  }, [pages, initialPage, onPageChange]);

  useEffect(() => {
    if (!keyboardEnabled) return;
    const onKey = (event: KeyboardEvent) => {
      if (isTypingTarget(event)) return;
      if (event.key === 'ArrowLeft' && onPrevChapter) { event.preventDefault(); onPrevChapter(); }
      if (event.key === 'ArrowRight' && onNextChapter) { event.preventDefault(); onNextChapter(); }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [keyboardEnabled, onPrevChapter, onNextChapter]);

  if (pages.length === 0) {
    return <div className="mx-auto my-8 max-w-2xl rounded-xl border border-gray-800 bg-[#16161a] p-8 text-center text-gray-300">
      <p className="text-base font-semibold text-white">Chương này chưa có trang ảnh nào.</p>
      <p className="mt-1 text-sm text-gray-400">Vui lòng chuyển sang chương khác hoặc quay lại sau.</p>
    </div>;
  }

  return <div ref={container} className="flex w-full flex-col items-center bg-[#0a0a0c] py-4">
    <div className={`mx-auto flex w-full flex-col ${widthClass} ${pageGap ? 'gap-2' : 'gap-0'}`}>
      {pages.map((page, index) => <PageImage key={page.pageNumber + ':' + page.imageUrl} page={page} eager={index < 2} />)}
    </div>
  </div>;
}

function PagedReader({ pages, startPage, widthClass, keyboardEnabled, onPageChange, onPrevChapter, onNextChapter }: ModeProps) {
  const total = pages.length;
  const [page, setPage] = useState(() => (total > 0 ? Math.min(Math.max(startPage, 1), total) : 1));
  const top = useRef<HTMLDivElement>(null);

  const goTo = useCallback((target: number) => {
    if (total === 0) {
      if (target < 1) onPrevChapter?.();
      else onNextChapter?.();
      return;
    }
    if (target < 1) { onPrevChapter?.(); return; }
    if (target > total) { onNextChapter?.(); return; }
    setPage(target);
    onPageChange?.(target);
    top.current?.scrollIntoView({ block: 'start', behavior: 'instant' });
  }, [total, onPageChange, onPrevChapter, onNextChapter]);

  useEffect(() => {
    if (!keyboardEnabled) return;
    const onKey = (event: KeyboardEvent) => {
      if (isTypingTarget(event)) return;
      if (event.key === 'ArrowLeft') { event.preventDefault(); goTo(page - 1); }
      if (event.key === 'ArrowRight') { event.preventDefault(); goTo(page + 1); }
      if (event.key === 'Home') { event.preventDefault(); goTo(1); }
      if (event.key === 'End') { event.preventDefault(); goTo(total); }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [keyboardEnabled, goTo, page, total]);

  // Warm the browser cache with the next two pages so flipping feels instant.
  useEffect(() => {
    if (total === 0) return;
    pages.slice(page, page + 2).forEach(next => preloadImage(next.imageUrl));
  }, [pages, page, total]);

  if (total === 0) {
    return <div ref={top} className="mx-auto my-8 max-w-2xl rounded-xl border border-gray-800 bg-[#16161a] p-8 text-center text-gray-300">
      <p className="text-base font-semibold text-white">Chương này chưa có trang ảnh nào.</p>
      <p className="mt-1 text-sm text-gray-400">Vui lòng chuyển sang chương khác hoặc quay lại sau.</p>
      {(onPrevChapter || onNextChapter) && <div className="mt-4 flex justify-center gap-3">
        {onPrevChapter && <button onClick={onPrevChapter} className="rounded-lg bg-gray-800 px-3 py-1.5 text-sm hover:bg-gray-700">Chương trước</button>}
        {onNextChapter && <button onClick={onNextChapter} className="rounded-lg bg-violet-600 px-3 py-1.5 text-sm text-white hover:bg-violet-500">Chương sau</button>}
      </div>}
    </div>;
  }

  const onImageClick = (event: MouseEvent<HTMLDivElement>) => {
    if ((event.target as HTMLElement).closest('button, a')) return;
    const box = event.currentTarget.getBoundingClientRect();
    goTo(event.clientX - box.left < box.width / 2 ? page - 1 : page + 1);
  };

  const safeIndex = Math.min(Math.max(page, 1), total) - 1;
  const current = pages[safeIndex];
  if (!current) return null;
  const controls = <div className="flex items-center justify-center gap-3 py-3 text-sm">
    <button onClick={() => goTo(page - 1)} disabled={page === 1 && !onPrevChapter} className="flex items-center gap-1 rounded-lg bg-gray-800 px-3 py-1.5 transition hover:bg-gray-700 disabled:opacity-40">
      <ChevronLeft className="h-4 w-4" /> {page === 1 ? 'Chương trước' : 'Trang trước'}
    </button>
    <label className="flex items-center gap-2 text-gray-300">
      <span className="sr-only">Chọn trang</span>
      <select value={page} onChange={event => goTo(Number(event.target.value))} className="rounded-lg border border-gray-700 bg-[#16161a] px-2 py-1">
        {pages.map(item => <option key={item.pageNumber} value={item.pageNumber}>Trang {item.pageNumber}</option>)}
      </select>
      <span>/ {total}</span>
    </label>
    <button onClick={() => goTo(page + 1)} disabled={page === total && !onNextChapter} className="flex items-center gap-1 rounded-lg bg-gray-800 px-3 py-1.5 transition hover:bg-gray-700 disabled:opacity-40">
      {page === total ? 'Chương sau' : 'Trang sau'} <ChevronRight className="h-4 w-4" />
    </button>
  </div>;

  return <div ref={top} className="w-full scroll-mt-20 bg-[#0a0a0c] py-2">
    {controls}
    <div className={`mx-auto w-full cursor-pointer select-none ${widthClass}`} onClick={onImageClick} title="Bấm nửa trái để lùi, nửa phải để sang trang">
      <PageImage key={current.pageNumber + ':' + current.imageUrl} page={current} eager />
    </div>
    {controls}
  </div>;
}

export function ReaderCanvas({ pages, currentPage = 1, onPageChange, onPrevChapter, onNextChapter, keyboardEnabled = true }: {
  pages: ReaderPage[];
  /** Page to start from when the reader (or a reading mode) mounts. */
  currentPage?: number;
  onPageChange?: (page: number) => void;
  onPrevChapter?: () => void;
  onNextChapter?: () => void;
  keyboardEnabled?: boolean;
}) {
  const [settings] = useReaderSettings();
  const props: ModeProps = {
    pages, startPage: currentPage, widthClass: READER_WIDTH_CLASS[settings.readerWidth], pageGap: settings.pageGap,
    keyboardEnabled, onPageChange, onPrevChapter, onNextChapter,
  };
  // Different components per mode: switching remounts and resumes from the current page.
  return settings.readingMode === 'PAGED' ? <PagedReader {...props} /> : <VerticalReader {...props} />;
}
