'use client'
import { useEffect, useState } from 'react'
import { fetchGenres, GenreSummary } from '@/lib/api'

interface GenreExplorerProps {
  selectedGenre?: string
  onSelectGenre?: (genre: string) => void
}

const FALLBACK_GENRES: GenreSummary[] = [
  { id: 'action', name: 'Action', mangaCount: 0 },
  { id: 'adventure', name: 'Adventure', mangaCount: 0 },
  { id: 'comedy', name: 'Comedy', mangaCount: 0 },
  { id: 'drama', name: 'Drama', mangaCount: 0 },
  { id: 'fantasy', name: 'Fantasy', mangaCount: 0 },
  { id: 'romance', name: 'Romance', mangaCount: 0 },
  { id: 'slice-of-life', name: 'Slice of Life', mangaCount: 0 },
  { id: 'supernatural', name: 'Supernatural', mangaCount: 0 },
]

export default function GenreExplorer({
  selectedGenre = 'All',
  onSelectGenre,
}: GenreExplorerProps) {
  const [genres, setGenres] = useState<GenreSummary[]>(FALLBACK_GENRES)
  const [showAll, setShowAll] = useState(false)

  useEffect(() => {
    let active = true
    fetchGenres()
      .then((data) => {
        if (active && Array.isArray(data) && data.length > 0) {
          setGenres(data)
        }
      })
      .catch(() => {})
    return () => {
      active = false
    }
  }, [])

  const visibleGenres = showAll ? genres : genres.slice(0, 14)

  const handleSelect = (name: string) => {
    onSelectGenre?.(name)
  }

  return (
    <section className="py-10">
      <div className="flex items-baseline justify-between mb-5">
        <div className="flex items-center gap-3">
          <h2 className="text-xl font-bold" style={{ fontFamily: 'Outfit,sans-serif', color: '#f0f0f4' }}>
            Thể loại &amp; Thẻ (Genres)
          </h2>
          {selectedGenre !== 'All' && (
            <button
              type="button"
              onClick={() => handleSelect('All')}
              className="text-xs px-2.5 py-1 rounded-full bg-purple-500/15 text-purple-300 border border-purple-500/30 hover:bg-purple-500/25 transition cursor-pointer"
            >
              Đang lọc: {selectedGenre} ✕
            </button>
          )}
        </div>
        {genres.length > 14 && (
          <button
            type="button"
            onClick={() => setShowAll(prev => !prev)}
            className="text-sm font-medium cursor-pointer hover:underline"
            style={{ color: '#8b5cf6', fontFamily: 'Inter,sans-serif' }}
          >
            {showAll ? 'Thu gọn' : `Xem tất cả (${genres.length}) →`}
          </button>
        )}
      </div>

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => handleSelect('All')}
          className="flex items-center gap-1.5 px-4 py-2 rounded-full text-sm font-medium transition-all duration-150 cursor-pointer"
          style={{
            fontFamily: 'Inter,sans-serif',
            background: selectedGenre === 'All'
              ? 'linear-gradient(135deg,#8b5cf6,#7c3aed)'
              : 'rgba(255,255,255,0.05)',
            color: selectedGenre === 'All' ? '#fff' : '#a0a0b0',
            border: selectedGenre === 'All'
              ? '1px solid rgba(139,92,246,0.4)'
              : '1px solid rgba(255,255,255,0.07)',
            boxShadow: selectedGenre === 'All' ? '0 4px 12px rgba(139,92,246,0.3)' : 'none',
            transform: selectedGenre === 'All' ? 'scale(1.03)' : 'scale(1)',
          }}
        >
          Tất cả
        </button>

        {visibleGenres.map(g => {
          const isActive = g.name.toLowerCase() === selectedGenre.toLowerCase()
          return (
            <button
              key={g.id}
              type="button"
              onClick={() => handleSelect(isActive ? 'All' : g.name)}
              className="flex items-center gap-1.5 px-4 py-2 rounded-full text-sm font-medium transition-all duration-150 cursor-pointer"
              style={{
                fontFamily: 'Inter,sans-serif',
                background: isActive
                  ? 'linear-gradient(135deg,#8b5cf6,#7c3aed)'
                  : 'rgba(255,255,255,0.05)',
                color: isActive ? '#fff' : '#a0a0b0',
                border: isActive
                  ? '1px solid rgba(139,92,246,0.4)'
                  : '1px solid rgba(255,255,255,0.07)',
                boxShadow: isActive ? '0 4px 12px rgba(139,92,246,0.3)' : 'none',
                transform: isActive ? 'scale(1.03)' : 'scale(1)',
              }}
            >
              {g.name}
              <span
                className="text-xs px-1.5 py-0.5 rounded-full"
                style={{
                  background: isActive ? 'rgba(255,255,255,0.2)' : 'rgba(255,255,255,0.08)',
                  color: isActive ? '#fff' : '#808095',
                  fontFamily: 'JetBrains Mono,monospace',
                  fontSize: '10px',
                }}
              >
                {g.mangaCount}
              </span>
            </button>
          )
        })}
      </div>
    </section>
  )
}
