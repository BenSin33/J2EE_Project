'use client';
import { useEffect, type ReactNode } from 'react';
import { X } from 'lucide-react';
import { DEFAULT_READER_SETTINGS, ReaderWidth, ReadingMode, useReaderSettings } from '@/lib/readerSettings';

interface SettingsModalProps {
  isOpen: boolean;
  onClose: () => void;
}

function Option({ selected, onClick, children }: { selected: boolean; onClick: () => void; children: ReactNode }) {
  return <button
    type="button"
    aria-pressed={selected}
    onClick={onClick}
    className={`rounded-lg px-3 py-2 text-sm font-medium transition ${selected ? 'bg-violet-600 text-white' : 'bg-gray-800 text-gray-300 hover:bg-gray-700'}`}
  >{children}</button>;
}

const MODES: { value: ReadingMode; label: string }[] = [
  { value: 'VERTICAL', label: 'Cuộn dọc' },
  { value: 'PAGED', label: 'Từng trang' },
];
const WIDTHS: { value: ReaderWidth; label: string }[] = [
  { value: 'NORMAL', label: 'Vừa' },
  { value: 'WIDE', label: 'Rộng' },
  { value: 'FULL', label: 'Toàn màn hình' },
];

export function SettingsModal({ isOpen, onClose }: SettingsModalProps) {
  const [settings, update] = useReaderSettings();

  useEffect(() => {
    if (!isOpen) return;
    const onKey = (event: KeyboardEvent) => { if (event.key === 'Escape') onClose(); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-[100] flex items-center justify-center bg-black/60 backdrop-blur-sm p-4" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="reader-settings-title"
        className="bg-[#16161a] border border-gray-800 rounded-xl w-full max-w-md overflow-hidden shadow-2xl"
        onClick={event => event.stopPropagation()}
      >
        <div className="flex items-center justify-between p-4 border-b border-gray-800">
          <h2 id="reader-settings-title" className="font-bold text-lg text-white">Cài đặt đọc truyện</h2>
          <button onClick={onClose} className="text-gray-400 hover:text-white transition" aria-label="Đóng cài đặt">
            <X className="w-5 h-5" />
          </button>
        </div>
        <div className="p-6 flex flex-col gap-6">
          <div>
            <p className="block text-sm font-medium text-gray-400 mb-2">Chế độ đọc</p>
            <div className="grid grid-cols-2 gap-2">
              {MODES.map(mode => <Option key={mode.value} selected={settings.readingMode === mode.value} onClick={() => update({ readingMode: mode.value })}>{mode.label}</Option>)}
            </div>
          </div>
          <div>
            <p className="block text-sm font-medium text-gray-400 mb-2">Độ rộng trang</p>
            <div className="grid grid-cols-3 gap-2">
              {WIDTHS.map(width => <Option key={width.value} selected={settings.readerWidth === width.value} onClick={() => update({ readerWidth: width.value })}>{width.label}</Option>)}
            </div>
          </div>
          <label className={`flex items-center justify-between gap-3 text-sm ${settings.readingMode === 'PAGED' ? 'opacity-50' : ''}`}>
            <span className="font-medium text-gray-400">Khoảng cách giữa các trang (cuộn dọc)</span>
            <input
              type="checkbox"
              className="h-4 w-4 accent-violet-600"
              checked={settings.pageGap}
              disabled={settings.readingMode === 'PAGED'}
              onChange={event => update({ pageGap: event.target.checked })}
            />
          </label>
          <div className="rounded-lg bg-black/30 p-3 text-xs leading-relaxed text-gray-400">
            <p className="mb-1 font-semibold text-gray-300">Phím tắt</p>
            <p><kbd className="rounded bg-gray-800 px-1">←</kbd> / <kbd className="rounded bg-gray-800 px-1">→</kbd>: chương trước / sau (cuộn dọc) · trang trước / sau (từng trang)</p>
            <p><kbd className="rounded bg-gray-800 px-1">Home</kbd> / <kbd className="rounded bg-gray-800 px-1">End</kbd>: trang đầu / cuối (từng trang) · <kbd className="rounded bg-gray-800 px-1">Esc</kbd>: đóng hộp này</p>
          </div>
          <div className="flex justify-between gap-2">
            <button type="button" onClick={() => update(DEFAULT_READER_SETTINGS)} className="text-sm text-gray-400 transition hover:text-white">Khôi phục mặc định</button>
            <button type="button" onClick={onClose} className="rounded-lg bg-violet-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-violet-500">Xong</button>
          </div>
          <p className="-mt-3 text-xs text-gray-500">Cài đặt được lưu trên trình duyệt này.</p>
        </div>
      </div>
    </div>
  );
}
