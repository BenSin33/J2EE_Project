import { RatingPanel } from '@/components/manga/RatingPanel';
import { CommentSection } from '@/components/comments/CommentSection';
import { FollowMangaButton } from '@/components/library/FollowMangaButton';
import { MangaHero } from '@/components/manga/MangaHero';
import { MangaInfo } from '@/components/manga/MangaInfo';
import { ChapterList } from '@/components/manga/ChapterList';
import { ReadActions } from '@/components/manga/ReadActions';
import Link from 'next/link';
import { Navbar } from '@/components/common/Navbar';
import { Footer } from '@/components/common/Footer';
import { Manga, Chapter } from '@/types/manga';
import { fetchMangaById, fetchChaptersByMangaId, resolveCoverUrl } from '@/lib/api';
import { contentRatingLabel, statusLabel } from '@/lib/mangaLabels';

const DEFAULT_MOCK_MANGA: Manga = {
  id: 'demo',
  title: 'Solo Leveling',
  description: '10 years ago, after "the Gate" that connected the real world with the monster world opened, some of the ordinary, everyday people received the power to hunt monsters within the Gate. They are known as "Hunters". However, not all Hunters are powerful. My name is Sung Jin-Woo, an E-rank Hunter. I\'m someone who has to risk his life in the lowliest of dungeons, the "World\'s Weakest". Having no skills whatsoever to display, I barely earned the required money by fighting in low-leveled dungeons... at least until I found a hidden dungeon with the hardest difficulty within the D-rank dungeons!',
  status: 'ONGOING',
  contentRating: 'SAFE',
  coverArtUrl: 'https://uploads.mangadex.org/covers/32d76d19-8a05-4db0-9fc2-e0b0648fe9d0/37452d3c-9149-43c3-88bc-38fbcf6a26d7.jpg',
  tags: [
    { id: '1', name: 'Action' },
    { id: '2', name: 'Adventure' },
    { id: '3', name: 'Fantasy' }
  ],
  authors: [{ id: 'a1', name: 'Chugong' }],
  artists: [],
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString()
};

const DEFAULT_MOCK_CHAPTERS: Chapter[] = [
  {
    id: '33333333-3333-4333-8333-333333333333',
    mangaId: 'demo',
    title: 'The Awakening (Demo Chapter)',
    chapterNumber: '1',
    pages: [],
    publishAt: new Date().toISOString(),
    readableAt: new Date().toISOString(),
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString()
  }
];

export default async function MangaDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;

  // The Solo Leveling mock is only for the /manga/demo page; real ids never fall back to it.
  let manga: Manga | null = id === 'demo' ? DEFAULT_MOCK_MANGA : null;
  let chapters: Chapter[] = id === 'demo' ? DEFAULT_MOCK_CHAPTERS : [];

  if (id && id !== 'demo') {
    try {
      const remoteManga = await fetchMangaById(id);
      if (remoteManga && remoteManga.id) {
        manga = {
          id: remoteManga.id,
          title: remoteManga.title || 'Không có tiêu đề',
          description: remoteManga.description || 'Chưa có mô tả cho truyện này.',
          status: ((remoteManga.status || 'ONGOING').toUpperCase() as Manga['status']),
          contentRating: ((remoteManga.contentRating || 'SAFE').toUpperCase() as Manga['contentRating']),
          coverArtUrl: resolveCoverUrl(
            remoteManga.coverImageUrl || remoteManga.coverUrl || remoteManga.coverArtUrl,
            remoteManga.id,
            DEFAULT_MOCK_MANGA.coverArtUrl
          ),
          tags: Array.isArray(remoteManga.tags) && remoteManga.tags.length > 0 ? remoteManga.tags : [{ id: '1', name: remoteManga.originType?.toUpperCase() || 'Manga' }],
          authors: Array.isArray(remoteManga.authors) ? remoteManga.authors : [],
          artists: remoteManga.artists || [],
          createdAt: remoteManga.createdAt || new Date().toISOString(),
          updatedAt: remoteManga.updatedAt || new Date().toISOString()
        };
      }
    } catch {
      // Rendered below as a "not found / backend unavailable" message.
    }

    try {
      const remoteChapters = await fetchChaptersByMangaId(id);
      if (Array.isArray(remoteChapters) && remoteChapters.length > 0) {
        chapters = remoteChapters.map((ch: { id: string; mangaId?: string; title?: string; chapterNumber?: string; publishAt?: string; createdAt?: string }) => ({
          id: ch.id,
          mangaId: ch.mangaId || id,
          title: ch.title || `Chương ${ch.chapterNumber || ''}`,
          chapterNumber: ch.chapterNumber || '1',
          pages: [],
          publishAt: ch.publishAt || ch.createdAt || new Date().toISOString(),
          readableAt: ch.publishAt || ch.createdAt || new Date().toISOString(),
          createdAt: ch.createdAt || new Date().toISOString(),
          updatedAt: ch.createdAt || new Date().toISOString()
        }));
      }
    } catch {
      // Keep empty chapters if fetch fails
    }
  }

  if (!manga) {
    return (
      <div className="min-h-screen bg-[#0a0a0c] text-gray-100 flex flex-col">
        <Navbar />
        <main className="flex-1 flex items-center justify-center px-4 py-16">
          <div role="alert" className="max-w-md rounded-xl border border-gray-800 bg-[#16161a] p-8 text-center">
            <h1 className="text-2xl font-bold text-white">Không tìm thấy truyện</h1>
            <p className="mt-2 text-gray-400">Truyện không tồn tại, đã bị gỡ, hoặc máy chủ đang tạm thời không phản hồi. Vui lòng thử lại sau.</p>
            <div className="mt-6 flex justify-center gap-3">
              <Link href={`/manga/${id}`} className="rounded-lg bg-gray-700 px-4 py-2 transition hover:bg-gray-600">Thử lại</Link>
              <Link href="/" className="rounded-lg bg-violet-600 px-4 py-2 text-white transition hover:bg-violet-500">← Về trang chủ</Link>
            </div>
          </div>
        </main>
        <Footer />
      </div>
    );
  }

  const latestUpdate = chapters.length > 0 ? chapters[chapters.length - 1].publishAt : manga.updatedAt;
  const details: [string, string][] = [
    ['Tác giả', manga.authors.length > 0 ? manga.authors.map(a => a.name).join(', ') : 'Đang cập nhật'],
    ['Trạng thái', statusLabel(manga.status)],
    ['Độ tuổi', contentRatingLabel(manga.contentRating)],
    ['Số chương', String(chapters.length)],
    ['Cập nhật', new Date(latestUpdate).toLocaleDateString('vi-VN')],
  ];

  return (
    <div className="min-h-screen bg-[#0a0a0c] text-gray-100 flex flex-col">
      <Navbar />
      <main className="flex-1 w-full pb-12">
        <MangaHero manga={manga} actions={<ReadActions mangaId={id} chapters={chapters} />} />

        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 mt-8 grid grid-cols-1 lg:grid-cols-3 gap-8">
          <div className="lg:col-span-2">
            <MangaInfo manga={manga} />
            <RatingPanel key={`rating-${id}`} mangaId={id} />
            <FollowMangaButton key={`follow-${id}`} mangaId={id} />
            <ChapterList mangaId={id} chapters={chapters} />
            <CommentSection key={`comment-${id}`} mangaId={id} />
          </div>
          <div className="hidden lg:block space-y-6">
            <div className="bg-[#16161a] border border-gray-800 rounded-xl p-6">
              <h3 className="font-bold text-lg mb-4 text-white">Thông tin truyện</h3>
              <dl className="space-y-3 text-sm">
                {details.map(([label, value]) => (
                  <div key={label} className="flex justify-between gap-4">
                    <dt className="text-gray-500">{label}</dt>
                    <dd className="text-right text-gray-200 font-medium">{value}</dd>
                  </div>
                ))}
              </dl>
            </div>
          </div>
        </div>
      </main>
      <Footer />
    </div>
  );
}
