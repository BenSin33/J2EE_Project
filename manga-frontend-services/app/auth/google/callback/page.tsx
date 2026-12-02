'use client'

import { useEffect, useRef, useState } from 'react'
import { useRouter } from 'next/navigation'
import Link from 'next/link'
import { Loader2, AlertCircle } from 'lucide-react'
import { axiosClient } from '@/lib/axiosClient'
import { useAuthStore } from '@/store/authStore'

export default function GoogleOAuthCallbackPage() {
  const router = useRouter()
  const login = useAuthStore((state) => state.login)
  const [errorMessage, setErrorMessage] = useState('')
  const oauthPayloadRef = useRef<{ token: string; redirect: string } | null>(null)

  useEffect(() => {
    let cancelled = false

    async function completeOAuthLogin() {
      // Đọc token từ hash ở lần mount đầu và lưu vào ref để tương thích React Strict Mode (chạy useEffect 2 lần ở chế độ dev)
      if (!oauthPayloadRef.current) {
        const hash = window.location.hash.startsWith('#')
          ? window.location.hash.slice(1)
          : window.location.hash
        const hashParams = new URLSearchParams(hash)
        const hashToken = hashParams.get('token')
        const hashRedirect = hashParams.get('redirect') || '/'

        if (hashToken) {
          oauthPayloadRef.current = { token: hashToken, redirect: hashRedirect }
          // Xóa ngay JWT khỏi thanh địa chỉ trình duyệt sau khi đã giữ an toàn trong ref
          window.history.replaceState(null, '', '/auth/google/callback')
        }
      }

      const payload = oauthPayloadRef.current
      if (!payload?.token) {
        if (!cancelled) {
          setErrorMessage('Không nhận được mã phiên đăng nhập từ Google. Vui lòng thử đăng nhập lại.')
        }
        return
      }

      const { token, redirect: rawRedirect } = payload

      try {
        const { data } = await axiosClient.get('/auth/me', {
          headers: { Authorization: `Bearer ${token}` },
        })
        if (cancelled) return

        login(
          {
            id: data.id,
            username: data.username,
            email: data.email,
            role: data.role,
            avatarUrl: data.avatarUrl,
            coins: data.coins,
            isVip: data.isVip,
            authProvider: data.authProvider || 'GOOGLE',
          },
          token
        )

        const safeRedirect =
          rawRedirect.startsWith('/') && !rawRedirect.startsWith('//') ? rawRedirect : '/'
        if (safeRedirect !== '/') {
          router.replace(safeRedirect)
        } else if (data.role === 'ROLE_ADMIN' || data.role === 'ADMIN') {
          router.replace('/admin')
        } else {
          router.replace('/')
        }
      } catch {
        if (!cancelled) {
          setErrorMessage('Không thể xác thực thông tin tài khoản sau khi đăng nhập Google. Vui lòng thử lại.')
        }
      }
    }

    completeOAuthLogin()
    return () => {
      cancelled = true
    }
  }, [login, router])

  return (
    <div className="min-h-screen flex items-center justify-center p-4 bg-[#121214] text-gray-100 font-body">
      <div className="glass max-w-md w-full rounded-2xl p-8 border border-white/10 text-center shadow-2xl space-y-4">
        {errorMessage ? (
          <>
            <div className="w-14 h-14 mx-auto rounded-2xl bg-red-500/10 border border-red-500/20 flex items-center justify-center text-red-400">
              <AlertCircle className="w-7 h-7" />
            </div>
            <h1 className="text-xl font-bold text-white">Đăng nhập Google thất bại</h1>
            <p className="text-sm text-gray-400 leading-relaxed">{errorMessage}</p>
            <div className="pt-2 flex justify-center gap-3">
              <Link
                href="/login"
                className="px-5 py-2.5 rounded-xl bg-purple-600 hover:bg-purple-500 text-white text-sm font-medium transition"
              >
                Quay lại trang đăng nhập
              </Link>
              <Link
                href="/"
                className="px-4 py-2.5 rounded-xl bg-gray-800 hover:bg-gray-700 text-gray-300 text-sm font-medium transition"
              >
                Trang chủ
              </Link>
            </div>
          </>
        ) : (
          <>
            <Loader2 className="w-10 h-10 animate-spin text-purple-400 mx-auto" />
            <h1 className="text-xl font-bold text-white">Đang hoàn tất đăng nhập với Google...</h1>
            <p className="text-sm text-gray-400">
              Hệ thống đang đồng bộ hồ sơ tài khoản MangaHub và chuyển bạn quay lại trang web.
            </p>
          </>
        )}
      </div>
    </div>
  )
}

