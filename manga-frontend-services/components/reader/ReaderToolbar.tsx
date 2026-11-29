'use client';
import { Settings, ChevronLeft, ChevronRight, BookOpen } from 'lucide-react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { ChapterNavItem } from '@/types/reader';

interface ReaderToolbarProps {
  mangaId: string;
  chapterId: string;
  chapterNumber: string;
  chapters: ChapterNavItem[];
  prevChapter: ChapterNavItem | null;
  nextChapter: ChapterNavItem | null;
  onOpenSettings: () => void;
}

const navButton = 'p-2 rounded-full transition';

export function ReaderToolbar({ mangaId, chapterId, chapterNumber, chapters, prevChapter, nextChapter, onOpenSettings }: ReaderToolbarProps) {
  const router = useRouter();
  return (
    <div className="fixed bottom-0 left-0 right-0 bg-[#16161a]/90 backdrop-blur-md border-t border-gray-800 p-3 sm:p-4 z-50">
      <div className="max-w-4xl mx-auto flex items-center justify-between gap-2">
        <Link href={`/manga/${mangaId}`} className="flex items-center gap-2 text-gray-400 hover:text-white transition">
          <BookOpen className="w-5 h-5" />
          <span className="hidden sm:inline">Chi tiết</span>
        </Link>

        <div className="flex items-center gap-2 sm:gap-4">
          {prevChapter ? (
            <Link href={`/chapter/${prevChapter.id}`} className={`${navButton} bg-gray-800 hover:bg-gray-700`} aria-label={`Chương trước (${prevChapter.chapterNumber})`} title={`Chương ${prevChapter.chapterNumber}`}>
              <ChevronLeft className="w-5 h-5" />
            </Link>
          ) : (
            <span className={`${navButton} bg-gray-800/50 text-gray-600`} aria-disabled="true" title="Đây là chương đầu tiên"><ChevronLeft className="w-5 h-5" /></span>
          )}

          {chapters.length > 1 ? (
            <label>
              <span className="sr-only">Chọn chương</span>
              <select
                value={chapterId}
                onChange={event => router.push(`/chapter/${event.target.value}`)}
                className="max-w-[9rem] sm:max-w-[14rem] truncate rounded-lg border border-gray-700 bg-[#0a0a0c] px-2 py-1.5 text-sm font-semibold text-gray-200"
              >
                {chapters.map(item => <option key={item.id} value={item.id}>Chương {item.chapterNumber}{item.title ? ` — ${item.title}` : ''}</option>)}
              </select>
            </label>
          ) : (
            <span className="font-semibold text-gray-200">Chương {chapterNumber}</span>
          )}

          {nextChapter ? (
            <Link href={`/chapter/${nextChapter.id}`} className={`${navButton} bg-violet-600 hover:bg-violet-500 text-white`} aria-label={`Chương sau (${nextChapter.chapterNumber})`} title={`Chương ${nextChapter.chapterNumber}`}>
              <ChevronRight className="w-5 h-5" />
            </Link>
          ) : (
            <span className={`${navButton} bg-gray-800/50 text-gray-600`} aria-disabled="true" title="Đây là chương mới nhất"><ChevronRight className="w-5 h-5" /></span>
          )}
        </div>

        <button
          onClick={onOpenSettings}
          className="flex items-center gap-2 text-gray-400 hover:text-white transition"
          aria-label="Cài đặt đọc truyện"
        >
          <Settings className="w-5 h-5" />
          <span className="hidden sm:inline">Cài đặt</span>
        </button>
      </div>
    </div>
  );
}
