import { Manga } from '@/types/manga';

export const MANGA_STATUS_LABEL: Record<Manga['status'], string> = {
  ONGOING: 'Đang tiến hành',
  COMPLETED: 'Hoàn thành',
  CANCELLED: 'Đã hủy',
  HIATUS: 'Tạm ngưng',
};

export const CONTENT_RATING_LABEL: Record<Manga['contentRating'], string> = {
  SAFE: 'Mọi lứa tuổi',
  SUGGESTIVE: 'Gợi cảm (13+)',
  EROTICA: 'Nhạy cảm (16+)',
  PORNOGRAPHIC: 'Người lớn (18+)',
};

export function statusLabel(status: string) {
  return MANGA_STATUS_LABEL[status as Manga['status']] ?? status;
}

export function contentRatingLabel(rating: string) {
  return CONTENT_RATING_LABEL[rating as Manga['contentRating']] ?? rating;
}
