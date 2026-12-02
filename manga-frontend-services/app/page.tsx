'use client';
import { Suspense, useCallback, useState } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import Navbar from '@/components/home/Navbar';
import Hero from '@/components/home/Hero';
import RecentlyUpdated from '@/components/home/RecentlyUpdated';
import TopTrending from '@/components/home/TopTrending';
import GenreExplorer from '@/components/home/GenreExplorer';
import Footer from '@/components/home/Footer';

function HomeContent() {
  const [darkMode, setDarkMode] = useState(true);
  const router = useRouter();
  const searchParams = useSearchParams();

  const searchQuery = searchParams.get('q') || '';
  const selectedGenre = searchParams.get('tag') || 'All';

  const updateFilters = useCallback(
    (nextQuery: string, nextGenre: string) => {
      const params = new URLSearchParams();
      if (nextQuery.trim()) params.set('q', nextQuery.trim());
      if (nextGenre && nextGenre !== 'All') params.set('tag', nextGenre);
      const qs = params.toString();
      router.replace(qs ? `/?${qs}` : '/', { scroll: false });
    },
    [router]
  );

  const handleSearchSubmit = useCallback(
    (keyword: string) => {
      updateFilters(keyword, selectedGenre);
      if (typeof document !== 'undefined') {
        document.getElementById('recently-updated')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
    },
    [selectedGenre, updateFilters]
  );

  const handleSelectGenre = useCallback(
    (genre: string) => {
      updateFilters(searchQuery, genre);
    },
    [searchQuery, updateFilters]
  );

  const handleClearFilters = useCallback(() => {
    router.replace('/', { scroll: false });
  }, [router]);

  return (
    <div className="min-h-screen" style={{ background: '#121214' }}>
      <Navbar
        darkMode={darkMode}
        onToggleDark={() => setDarkMode(d => !d)}
        initialQuery={searchQuery}
        onSearchSubmit={handleSearchSubmit}
        onGenreSelect={handleSelectGenre}
      />
      <main>
        <Hero />
        <div className="max-w-[1440px] mx-auto px-6 lg:px-10">
          <GenreExplorer
            selectedGenre={selectedGenre}
            onSelectGenre={handleSelectGenre}
          />
          <RecentlyUpdated
            searchQuery={searchQuery}
            selectedGenre={selectedGenre}
            onClearFilters={handleClearFilters}
          />
          <TopTrending />
        </div>
      </main>
      <Footer />
    </div>
  );
}

export default function Home() {
  return (
    <Suspense fallback={<div className="min-h-screen" style={{ background: '#121214' }} />}>
      <HomeContent />
    </Suspense>
  );
}
