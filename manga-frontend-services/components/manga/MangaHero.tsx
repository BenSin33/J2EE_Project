import Image from 'next/image';
import type { ReactNode } from 'react';
import { Manga } from '@/types/manga';
import { contentRatingLabel, statusLabel } from '@/lib/mangaLabels';

interface MangaHeroProps {
  manga: Manga;
  /** Read buttons rendered under the title (client component). */
  actions?: ReactNode;
}

export function MangaHero({ manga, actions }: MangaHeroProps) {
  return (
    <div className="relative w-full min-h-[max(45vh,400px)] overflow-hidden">
      <div className="absolute inset-0 z-0">
        <Image
          src={manga.coverArtUrl}
          alt={`${manga.title} background`}
          fill
          className="object-cover opacity-20 blur-xl"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-[#0a0a0c] via-[#0a0a0c]/80 to-transparent" />
      </div>
      
      <div className="relative z-10 max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 min-h-[max(45vh,400px)] flex items-end pb-8 pt-24">
        <div className="flex flex-col md:flex-row gap-8 items-end md:items-end w-full">
          <div className="flex-shrink-0 w-40 md:w-56 aspect-[2/3] relative rounded-lg overflow-hidden shadow-2xl border border-gray-700">
            <Image
              src={manga.coverArtUrl}
              alt={manga.title}
              fill
              className="object-cover"
              priority
            />
          </div>
          <div className="flex-1 pb-2">
            <h1 className="text-3xl md:text-5xl font-bold text-white mb-2">{manga.title}</h1>
            {manga.authors.length > 0 && (
              <h2 className="text-lg text-gray-400 mb-4 font-medium">{manga.authors.map(a => a.name).join(', ')}</h2>
            )}
            <div className="flex flex-wrap items-center gap-2">
              <span className="px-3 py-1 bg-violet-600 text-white text-xs font-bold rounded-md">
                {statusLabel(manga.status)}
              </span>
              <span className="px-3 py-1 bg-white/10 text-gray-200 text-xs font-medium rounded-md">
                {contentRatingLabel(manga.contentRating)}
              </span>
            </div>
            {actions}
          </div>
        </div>
      </div>
    </div>
  );
}
