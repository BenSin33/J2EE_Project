'use client';
import { useState } from 'react';
import Link from 'next/link';
import { Chapter } from '@/types/manga';
import { ArrowDownUp, Check, Clock } from 'lucide-react';
import { useMangaProgress } from './useMangaProgress';

/** Chapters must be passed in ascending reading order (as the backend returns them). */
export function ChapterList({ mangaId, chapters }: { mangaId: string; chapters: Chapter[] }) {
  const [newestFirst, setNewestFirst] = useState(true);
  const progress = useMangaProgress(mangaId);
  const readingIndex = progress ? chapters.findIndex(chapter => chapter.id === progress.chapterId) : -1;
  const ordered = chapters.map((chapter, index) => ({ chapter, index }));
  if (newestFirst) ordered.reverse();

  return (
    <div className="mt-8">
      <div className="mb-4 flex items-center justify-between gap-3">
        <h3 className="text-xl font-bold text-gray-100">Danh sách chương <span className="text-sm font-normal text-gray-500">({chapters.length})</span></h3>
        {chapters.length > 1 && <button
          type="button"
          onClick={() => setNewestFirst(value => !value)}
          className="flex items-center gap-1.5 rounded-lg bg-white/5 px-3 py-1.5 text-sm text-gray-300 transition hover:bg-white/10"
        >
          <ArrowDownUp className="h-4 w-4" /> {newestFirst ? 'Mới nhất trước' : 'Cũ nhất trước'}
        </button>}
      </div>
      <div className="flex flex-col gap-2 max-h-[500px] overflow-y-auto pr-2 custom-scrollbar">
        {chapters.length === 0 ? (
          <p className="text-gray-400 italic">Truyện chưa có chương nào.</p>
        ) : (
          ordered.map(({ chapter, index }) => {
            const isReading = index === readingIndex;
            // Reading is assumed sequential: chapters before the saved one count as read.
            const isRead = readingIndex >= 0 && index < readingIndex;
            const date = chapter.publishAt || chapter.createdAt;
            return <Link
              key={chapter.id}
              href={`/chapter/${chapter.id}`}
              className={`flex items-center justify-between gap-3 p-4 bg-[#16161a] border rounded-xl hover:border-violet-500 hover:bg-[#1a1a24] transition group ${isReading ? 'border-violet-600' : 'border-gray-800'} ${isRead ? 'opacity-60' : ''}`}
            >
              <div className="flex min-w-0 items-center gap-2">
                {isRead && <Check className="h-4 w-4 shrink-0 text-emerald-400" aria-label="Đã đọc" />}
                <span className="truncate font-semibold text-gray-200 group-hover:text-violet-300 transition">
                  Chương {chapter.chapterNumber}{chapter.title && chapter.title !== `Chương ${chapter.chapterNumber}` ? `: ${chapter.title}` : ''}
                </span>
                {isReading && progress && <span className="shrink-0 rounded bg-violet-600/20 px-2 py-0.5 text-xs text-violet-300">
                  {progress.percentage >= 100 ? 'Đã đọc xong' : `Đang đọc · trang ${progress.lastPage}/${progress.totalPages}`}
                </span>}
              </div>
              <div className="flex shrink-0 items-center text-sm text-gray-500">
                <Clock className="w-4 h-4 mr-1.5" />
                {date ? new Date(date).toLocaleDateString('vi-VN') : 'Mới cập nhật'}
              </div>
            </Link>;
          })
        )}
      </div>
    </div>
  );
}
