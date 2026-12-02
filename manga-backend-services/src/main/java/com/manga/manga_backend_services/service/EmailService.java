package com.manga.manga_backend_services.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.util.Locale;

@Service
@Slf4j
public class EmailService {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired(required = false)
    private com.manga.manga_backend_services.client.NotificationMailClient notificationMailClient;

    @Value("${microservices.mail.remote-enabled:false}")
    private boolean remoteMailEnabled;

    @Value("${app.mail.enabled:true}")
    private boolean mailEnabled;

    @Value("${app.mail.from:MangaHub <mangahub.j2ee@gmail.com>}")
    private String fromAddress;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    /**
     * Gửi email chung dạng HTML
     */
    @Async
    public void sendHtmlEmail(String toEmail, String subject, String htmlContent) {
        if (!mailEnabled) {
            log.info("[Spring Email DISABLED] Bỏ qua gửi email tới: {}, Tiêu đề: {}", toEmail, subject);
            return;
        }

        if (mailSender == null || mailUsername == null || mailUsername.isBlank()) {
            log.warn("[Spring Email MOCK] Chưa cấu hình SPRING_MAIL_USERNAME hoặc JavaMailSender. Nội dung email gửi tới [{}]:\n{}", toEmail, htmlContent);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(resolveFromAddress());
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("[Spring Email] Đã gửi thành công email tới: {}", toEmail);
        } catch (Exception e) {
            log.error("[Spring Email] Lỗi khi gửi email tới {}: {}", toEmail, e.getMessage());
        }
    }

    private String resolveFromAddress() {
        if (mailUsername != null && !mailUsername.isBlank()
                && (fromAddress == null || fromAddress.isBlank()
                || (fromAddress.contains("mangahub.j2ee@gmail.com")
                && !"mangahub.j2ee@gmail.com".equalsIgnoreCase(mailUsername.trim())))) {
            return "MangaHub <" + mailUsername.trim() + ">";
        }
        return fromAddress;
    }

    /**
     * Gửi mã OTP xác nhận tài khoản hoặc quên mật khẩu
     */
    @Async
    public void sendOtpEmail(String toEmail, String otpCode, String username) {
        if (remoteMailEnabled && notificationMailClient != null) {
            try {
                notificationMailClient.sendOtp(new com.manga.manga_backend_services.client.NotificationMailClient.OtpMailRequest(toEmail, otpCode, username));
                log.info("[OpenFeign -> notification-mail-service] Đã chuyển tiếp yêu cầu gửi OTP tới: {}", toEmail);
                return;
            } catch (Exception e) {
                log.warn("[OpenFeign fallback] Không gọi được notification-mail-service, chuyển sang gửi nội bộ: {}", e.getMessage());
            }
        }
        String safeName = (username != null && !username.isBlank()) ? username : "Độc giả";
        String subject = "MangaHub - Mã xác thực OTP đặt lại mật khẩu: " + otpCode;

        String html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"></head>
            <body style="margin: 0; padding: 0; background-color: #f1f5f9; font-family: 'Segoe UI', Arial, sans-serif;">
              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color: #f1f5f9; padding: 28px 16px;">
                <tr>
                  <td align="center">
                    <table role="presentation" width="540" cellpadding="0" cellspacing="0" style="max-width: 540px; width: 100%%; background-color: #ffffff; border-radius: 16px; border: 1px solid #e2e8f0; overflow: hidden;">
                      <tr>
                        <td style="background-color: #4f46e5; background: linear-gradient(135deg, #4f46e5 0%%, #9333ea 100%%); padding: 28px 24px; text-align: center;">
                          <h1 style="margin: 0; color: #ffffff; font-size: 22px; font-weight: 800; letter-spacing: 0.4px;">MangaHub Notification Service</h1>
                          <p style="margin: 6px 0 0 0; color: #e0e7ff; font-size: 13px;">Xác thực bảo mật tài khoản</p>
                        </td>
                      </tr>
                      <tr>
                        <td style="padding: 32px 28px; text-align: center; background-color: #ffffff;">
                          <h2 style="margin: 0 0 12px 0; color: #0f172a; font-size: 20px; font-weight: 700;">Xin chào %s!</h2>
                          <p style="margin: 0 0 8px 0; color: #334155; font-size: 15px; line-height: 1.6;">
                            Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản liên kết với email này.
                          </p>
                          <p style="margin: 0 0 22px 0; color: #334155; font-size: 15px; line-height: 1.6;">
                            Mã OTP bảo mật của bạn có hiệu lực trong <strong style="color: #0f172a;">10 phút</strong>:
                          </p>
                          <div style="display: inline-block; background-color: #eef2ff; border: 2px dashed #4f46e5; border-radius: 12px; padding: 16px 32px; margin: 4px 0 22px 0;">
                            <span style="font-family: 'Consolas', 'Courier New', monospace; font-size: 34px; font-weight: 800; letter-spacing: 8px; color: #312e81;">%s</span>
                          </div>
                          <p style="margin: 0; color: #64748b; font-size: 13px; line-height: 1.5;">
                            Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email hoặc đổi mật khẩu để bảo vệ tài khoản.
                          </p>
                        </td>
                      </tr>
                      <tr>
                        <td style="background-color: #f8fafc; border-top: 1px solid #e2e8f0; padding: 16px 24px; text-align: center;">
                          <p style="margin: 0; color: #64748b; font-size: 12px;">&copy; 2026 MangaHub Microservices. All rights reserved.</p>
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """.formatted(safeName, otpCode);

        sendHtmlEmail(toEmail, subject, html);
    }

    /**
     * Gửi email chào mừng khi đăng ký tài khoản thành công
     */
    @Async
    public void sendWelcomeEmail(String toEmail, String username) {
        if (remoteMailEnabled && notificationMailClient != null) {
            try {
                notificationMailClient.sendWelcome(new com.manga.manga_backend_services.client.NotificationMailClient.WelcomeMailRequest(toEmail, username));
                log.info("[OpenFeign -> notification-mail-service] Đã chuyển tiếp yêu cầu gửi Welcome Mail tới: {}", toEmail);
                return;
            } catch (Exception e) {
                log.warn("[OpenFeign fallback] Không gọi được notification-mail-service, chuyển sang gửi nội bộ: {}", e.getMessage());
            }
        }
        String safeName = (username != null && !username.isBlank()) ? username : "Độc giả mới";
        String subject = "Chào mừng bạn đến với MangaHub!";

        String html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"></head>
            <body style="margin: 0; padding: 0; background-color: #f1f5f9; font-family: 'Segoe UI', Arial, sans-serif;">
              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color: #f1f5f9; padding: 28px 16px;">
                <tr>
                  <td align="center">
                    <table role="presentation" width="540" cellpadding="0" cellspacing="0" style="max-width: 540px; width: 100%%; background-color: #ffffff; border-radius: 16px; border: 1px solid #e2e8f0; overflow: hidden;">
                      <tr>
                        <td style="background-color: #7c3aed; background: linear-gradient(135deg, #ec4899 0%%, #7c3aed 100%%); padding: 28px 24px; text-align: center;">
                          <h1 style="margin: 0; color: #ffffff; font-size: 22px; font-weight: 800;">MangaHub Community</h1>
                          <p style="margin: 6px 0 0 0; color: #fce7f3; font-size: 13px;">Chào mừng thành viên mới</p>
                        </td>
                      </tr>
                      <tr>
                        <td style="padding: 32px 28px; background-color: #ffffff;">
                          <h2 style="margin: 0 0 14px 0; color: #0f172a; font-size: 20px; font-weight: 700;">Chào mừng %s!</h2>
                          <p style="margin: 0 0 12px 0; color: #334155; font-size: 15px; line-height: 1.6;">
                            Tài khoản của bạn đã được đăng ký thành công trên nền tảng <strong style="color: #0f172a;">MangaHub</strong>.
                          </p>
                          <p style="margin: 0; color: #334155; font-size: 15px; line-height: 1.6;">
                            Tại MangaHub, bạn có thể đọc truyện chất lượng cao, lưu lịch sử đọc, đánh giá bình luận và theo dõi các chương mới nhất. Chúc bạn có những giây phút thư giãn tuyệt vời!
                          </p>
                        </td>
                      </tr>
                      <tr>
                        <td style="background-color: #f8fafc; border-top: 1px solid #e2e8f0; padding: 16px 24px; text-align: center;">
                          <p style="margin: 0; color: #64748b; font-size: 12px;">&copy; 2026 MangaHub Microservices. All rights reserved.</p>
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """.formatted(safeName);

        sendHtmlEmail(toEmail, subject, html);
    }

    /**
     * Gửi email biên lai nạp tiền VNPay thành công
     */
    @Async
    public void sendPaymentReceiptEmail(String toEmail, String username, Long amount, Long coins, String txnRef) {
        String safeName = (username != null && !username.isBlank()) ? username : "Độc giả";
        String formattedAmount = NumberFormat.getCurrencyInstance(Locale.of("vi", "VN")).format(amount != null ? amount : 0);
        String formattedCoins = NumberFormat.getIntegerInstance(Locale.of("vi", "VN")).format(coins != null ? coins : 0);
        String subject = "MangaHub - Xác nhận nạp xu thành công: " + txnRef;

        String html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"></head>
            <body style="margin: 0; padding: 0; background-color: #f1f5f9; font-family: 'Segoe UI', Arial, sans-serif;">
              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color: #f1f5f9; padding: 28px 16px;">
                <tr>
                  <td align="center">
                    <table role="presentation" width="540" cellpadding="0" cellspacing="0" style="max-width: 540px; width: 100%%; background-color: #ffffff; border-radius: 16px; border: 1px solid #e2e8f0; overflow: hidden;">
                      <tr>
                        <td style="background-color: #059669; background: linear-gradient(135deg, #059669 0%%, #0891b2 100%%); padding: 26px 24px; text-align: center;">
                          <h1 style="margin: 0; color: #ffffff; font-size: 22px; font-weight: 800;">Thanh Toán VNPay Thành Công!</h1>
                          <p style="margin: 6px 0 0 0; color: #d1fae5; font-size: 13px;">Biên lai điện tử MangaHub</p>
                        </td>
                      </tr>
                      <tr>
                        <td style="padding: 28px; background-color: #ffffff;">
                          <p style="margin: 0 0 10px 0; color: #0f172a; font-size: 15px; line-height: 1.6;">
                            Xin chào <strong style="color: #0f172a;">%s</strong>,
                          </p>
                          <p style="margin: 0 0 20px 0; color: #334155; font-size: 15px; line-height: 1.6;">
                            Giao dịch nạp xu vào tài khoản của bạn qua cổng <strong style="color: #0f172a;">VNPay</strong> đã hoàn tất thành công.
                          </p>
                          <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; border-collapse: separate;">
                            <tr>
                              <td style="padding: 12px 16px; color: #475569; font-size: 14px; border-bottom: 1px solid #e2e8f0;">Mã giao dịch (TxnRef):</td>
                              <td style="padding: 12px 16px; color: #0f172a; font-size: 14px; font-weight: 700; text-align: right; font-family: 'Consolas', 'Courier New', monospace; border-bottom: 1px solid #e2e8f0;">%s</td>
                            </tr>
                            <tr>
                              <td style="padding: 12px 16px; color: #475569; font-size: 14px; border-bottom: 1px solid #e2e8f0;">Số tiền thanh toán:</td>
                              <td style="padding: 12px 16px; color: #059669; font-size: 15px; font-weight: 700; text-align: right; border-bottom: 1px solid #e2e8f0;">%s</td>
                            </tr>
                            <tr>
                              <td style="padding: 12px 16px; color: #475569; font-size: 14px;">Số xu nhận được:</td>
                              <td style="padding: 12px 16px; color: #d97706; font-size: 18px; font-weight: 800; text-align: right;">+%s Xu</td>
                            </tr>
                          </table>
                          <p style="margin: 20px 0 0 0; color: #64748b; font-size: 13px; line-height: 1.5;">
                            Bạn có thể sử dụng xu này để mở khóa các chương truyện VIP hoặc ủng hộ nhóm dịch.
                          </p>
                        </td>
                      </tr>
                      <tr>
                        <td style="background-color: #f8fafc; border-top: 1px solid #e2e8f0; padding: 16px 24px; text-align: center;">
                          <p style="margin: 0; color: #64748b; font-size: 12px;">&copy; 2026 MangaHub Microservices. All rights reserved.</p>
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """.formatted(safeName, txnRef, formattedAmount, formattedCoins);

        sendHtmlEmail(toEmail, subject, html);
    }
}
