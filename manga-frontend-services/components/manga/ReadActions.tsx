'use client';
import Link from 'next/link';
import { BookOpen, Play, Sparkles } from 'lucide-react';
import { Chapter } from '@/types/manga';
import { useMangaProgress } from './useMangaProgress';

/** "Đọc từ đầu" / "Đọc tiếp" / "Chương mới nhất" buttons. Chapters must be in ascending reading order. */
export function ReadActions({ mangaId, chapters }: { mangaId: string; chapters: Chapter[] }) {
  const progress = useMangaProgress(mangaId);
  if (chapters.length === 0) return null;
  const first = chapters[0];
  const latest = chapters[chapters.length - 1];
  const resume = progress?.available ? chapters.find(chapter => chapter.id === progress.chapterId) : undefined;

  const primary = 'inline-flex items-center gap-2 rounded-lg bg-violet-600 px-5 py-2.5 font-semibold text-white shadow-lg shadow-violet-900/30 transition hover:bg-violet-500';
  const secondary = 'inline-flex items-center gap-2 rounded-lg bg-white/10 px-4 py-2.5 font-medium text-gray-100 transition hover:bg-white/20';

  return <div className="mt-5 flex flex-wrap items-center gap-3">
    {resume ? <>
      <Link href={`/chapter/${resume.id}`} className={primary}>
        <Play className="h-4 w-4" /> Đọc tiếp · Chương {resume.chapterNumber}
        {progress && progress.lastPage > 1 && <span className="text-xs font-normal text-violet-200">(trang {progress.lastPage}/{progress.totalPages})</span>}
      </Link>
      {resume.id !== first.id && <Link href={`/chapter/${first.id}`} className={secondary}><BookOpen className="h-4 w-4" /> Đọc từ đầu</Link>}
    </> : <Link href={`/chapter/${first.id}`} className={primary}><BookOpen className="h-4 w-4" /> Đọc từ đầu</Link>}
    {latest.id !== first.id && latest.id !== resume?.id && <Link href={`/chapter/${latest.id}`} className={secondary}><Sparkles className="h-4 w-4" /> Chương mới nhất ({latest.chapterNumber})</Link>}
  </div>;
}
