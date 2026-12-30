const SENDER_DEFAULT = "vortex@loogas.id";
const SENDER_NAME_DEFAULT = "Vortex";

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization"
    }
  });
}

function normalizeEmail(raw) {
  return String(raw || "").trim().toLowerCase();
}

function isValidEmail(email) {
  return /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email);
}

function toHex(buffer) {
  return Array.from(new Uint8Array(buffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function fromHex(hex) {
  const bytes = new Uint8Array(hex.length / 2);
  for (let i = 0; i < bytes.length; i++) {
    bytes[i] = parseInt(hex.slice(i * 2, i * 2 + 2), 16);
  }
  return bytes;
}

function timingSafeEqual(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

async function sha256Hex(text) {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return toHex(buf);
}

async function hashPassword(password) {
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const keyMaterial = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(password),
    "PBKDF2",
    false,
    ["deriveBits"]
  );
  const derived = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations: 100000, hash: "SHA-256" },
    keyMaterial,
    256
  );
  return `pbkdf2$${toHex(salt)}$${toHex(derived)}`;
}

async function verifyPassword(password, stored) {
  if (!stored || !stored.startsWith("pbkdf2$")) return false;
  const parts = stored.split("$");
  if (parts.length !== 3) return false;
  const salt = fromHex(parts[1]);
  const expected = parts[2];
  const keyMaterial = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(password),
    "PBKDF2",
    false,
    ["deriveBits"]
  );
  const derived = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations: 100000, hash: "SHA-256" },
    keyMaterial,
    256
  );
  return timingSafeEqual(toHex(derived), expected);
}

function generateOtpCode() {
  const arr = new Uint32Array(1);
  crypto.getRandomValues(arr);
  return String(arr[0] % 1000000).padStart(6, "0");
}

function buildWelcomeEmail(name, supportEmail) {
  const safeName = (name || "Pengguna Vortex").replace(/[<>&"]/g, "");
  const subject = "Selamat datang di Vortex";
  const text = [
    `Halo ${safeName},`,
    "",
    "Terima kasih sudah mendaftar di Vortex.",
    "Akun Anda sudah aktif dan siap digunakan untuk memutar berbagai format video serta streaming.",
    "",
    `Jika butuh bantuan atau ada masukan, balas email ini atau hubungi ${supportEmail}.`,
    "",
    "Salam hangat,",
    "Tim Vortex"
  ].join("\n");

  const html = `
  <div style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#f4f6f8;padding:28px 16px;color:#1e293b;">
    <div style="max-width:480px;margin:0 auto;background:#ffffff;border-radius:14px;padding:28px;border:1px solid #e2e8f0;">
      <div style="font-size:18px;font-weight:600;color:#0f172a;margin-bottom:12px;">Selamat datang di Vortex</div>
      <p style="font-size:14px;line-height:1.6;margin:0 0 12px;">Halo <strong>${safeName}</strong>,</p>
      <p style="font-size:14px;line-height:1.6;margin:0 0 16px;color:#475569;">
        Terima kasih sudah bergabung dengan Vortex. Akun Anda sudah aktif dan siap digunakan untuk memutar video lokal maupun streaming dengan nyaman.
      </p>
      <div style="background:#f8fafc;border-radius:10px;padding:12px 14px;font-size:13px;color:#475569;border:1px solid #e2e8f0;">
        Butuh bantuan? Hubungi kami kapan saja di <a href="mailto:${supportEmail}" style="color:#2b6cb0;text-decoration:none;">${supportEmail}</a>.
      </div>
      <p style="font-size:12px;color:#94a3b8;margin:20px 0 0;">Tim Vortex • Pemutar Video Android</p>
    </div>
  </div>`;
  return { subject, text, html };
}

function buildResetEmail(name, code, supportEmail) {
  const safeName = (name || "Pengguna Vortex").replace(/[<>&"]/g, "");
  const subject = `Kode Reset Kata Sandi Vortex: ${code}`;
  const text = [
    `Halo ${safeName},`,
    "",
    "Kami menerima permintaan untuk mengatur ulang kata sandi akun Vortex Anda.",
    `Kode verifikasi Anda: ${code}`,
    "",
    "Kode ini berlaku selama 15 menit. Jangan bagikan kode ini kepada siapa pun.",
    "Jika Anda tidak meminta reset kata sandi, abaikan saja email ini.",
    "",
    `Bantuan: ${supportEmail}`,
    "Tim Vortex"
  ].join("\n");

  const html = `
  <div style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#f4f6f8;padding:28px 16px;color:#1e293b;">
    <div style="max-width:480px;margin:0 auto;background:#ffffff;border-radius:14px;padding:28px;border:1px solid #e2e8f0;">
      <div style="font-size:18px;font-weight:600;color:#0f172a;margin-bottom:10px;">Reset Kata Sandi Vortex</div>
      <p style="font-size:14px;line-height:1.6;margin:0 0 16px;color:#475569;">
        Halo <strong>${safeName}</strong>, masukkan kode berikut di aplikasi Vortex untuk membuat kata sandi baru:
      </p>
      <div style="text-align:center;background:#f1f5f9;border:1px solid #cbd5e1;border-radius:12px;padding:16px;margin:0 0 16px;">
        <span style="font-size:28px;letter-spacing:8px;font-weight:600;color:#0f172a;font-family:monospace;">${code}</span>
      </div>
      <p style="font-size:13px;line-height:1.5;color:#64748b;margin:0 0 12px;">
        Kode berlaku selama <strong>15 menit</strong>. Jika Anda tidak mengajukan permintaan ini, silakan abaikan email ini.
      </p>
      <p style="font-size:12px;color:#94a3b8;margin:16px 0 0;">Bantuan: ${supportEmail} • Tim Vortex</p>
    </div>
  </div>`;
  return { subject, text, html };
}

async function sendTransactionalEmail(env, { to, subject, html, text, emailType }) {
  const senderEmail = env.SENDER_EMAIL || SENDER_DEFAULT;
  const senderName = env.SENDER_NAME || SENDER_NAME_DEFAULT;
  const logId = crypto.randomUUID();
  const now = Date.now();

  // 1. Prefer Brevo HTTP API when BREVO_API_KEY secret is configured (delivers to any recipient, 300/day free)
  if (env.BREVO_API_KEY) {
    try {
      const resp = await fetch("https://api.brevo.com/v3/smtp/email", {
        method: "POST",
        headers: {
          "api-key": env.BREVO_API_KEY,
          "Content-Type": "application/json",
          "Accept": "application/json"
        },
        body: JSON.stringify({
          sender: { name: senderName, email: senderEmail },
          replyTo: { name: senderName, email: SENDER_DEFAULT },
          to: [{ email: to }],
          subject,
          htmlContent: html,
          textContent: text
        })
      });
      if (resp.ok) {
        await env.DB.prepare(
          "INSERT INTO email_logs (id, recipient, email_type, provider, status, error, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
        ).bind(logId, to, emailType, "brevo", "sent", null, now).run();
        console.log(JSON.stringify({ event: "email_sent", provider: "brevo", emailType }));
        return { sent: true, provider: "brevo" };
      }
      const errText = await resp.text();
      await env.DB.prepare(
        "INSERT INTO email_logs (id, recipient, email_type, provider, status, error, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
      ).bind(logId, to, emailType, "brevo", "failed", errText.slice(0, 300), now).run();
      console.error(JSON.stringify({ event: "email_failed", provider: "brevo", status: resp.status }));
    } catch (err) {
      await env.DB.prepare(
        "INSERT INTO email_logs (id, recipient, email_type, provider, status, error, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
      ).bind(logId, to, emailType, "brevo", "error", String(err).slice(0, 300), now).run();
    }
  }

  // 2. Fallback to native Cloudflare Email Service binding
  if (env.EMAIL && typeof env.EMAIL.send === "function") {
    try {
      const result = await env.EMAIL.send({
        from: { email: senderEmail, name: senderName },
        replyTo: SENDER_DEFAULT,
        to,
        subject,
        html,
        text
      });
      await env.DB.prepare(
        "INSERT INTO email_logs (id, recipient, email_type, provider, status, error, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
      ).bind(logId, to, emailType, "cloudflare", "sent", result?.messageId || null, now).run();
      console.log(JSON.stringify({ event: "email_sent", provider: "cloudflare", emailType }));
      return { sent: true, provider: "cloudflare", messageId: result?.messageId };
    } catch (err) {
      const errMsg = String(err).slice(0, 300);
      await env.DB.prepare(
        "INSERT INTO email_logs (id, recipient, email_type, provider, status, error, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
      ).bind(logId, to, emailType, "cloudflare", "failed", errMsg, now).run();
      console.error(JSON.stringify({ event: "email_failed", provider: "cloudflare", error: errMsg }));
      return { sent: false, provider: "cloudflare", error: errMsg };
    }
  }

  return { sent: false, provider: "none", error: "No email provider configured" };
}

function serializeUser(row) {
  return {
    id: row.id,
    email: row.email,
    displayName: row.display_name || "",
    authProvider: row.auth_provider || "email",
    location: row.location || "",
    latitude: row.latitude ?? null,
    longitude: row.longitude ?? null
  };
}

export default {
  async fetch(request, env, ctx) {
    if (request.method === "OPTIONS") {
      return jsonResponse({ ok: true });
    }

    const url = new URL(request.url);
    const path = url.pathname;
    const supportEmail = env.SENDER_EMAIL || SENDER_DEFAULT;

    if (request.method === "GET" && (path === "/" || path === "/health")) {
      return jsonResponse({
        ok: true,
        service: "vortex-api",
        supportEmail: SENDER_DEFAULT,
        emailProvider: env.BREVO_API_KEY ? "brevo" : (env.EMAIL ? "cloudflare" : "none")
      });
    }

    if (request.method !== "POST") {
      return jsonResponse({ ok: false, error: "Metode tidak diizinkan." }, 405);
    }

    let body;
    try {
      body = await request.json();
    } catch {
      return jsonResponse({ ok: false, error: "Format JSON tidak valid." }, 400);
    }

    try {
      // 1. Register with Email + Password -> sends Welcome Email
      if (path === "/api/auth/register") {
        const email = normalizeEmail(body.email);
        const password = String(body.password || "");
        const displayName = String(body.displayName || "").trim() || email.split("@")[0];

        if (!isValidEmail(email)) {
          return jsonResponse({ ok: false, error: "Alamat email tidak valid." }, 400);
        }
        if (password.length < 6) {
          return jsonResponse({ ok: false, error: "Kata sandi minimal 6 karakter." }, 400);
        }

        const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
        if (existing) {
          return jsonResponse({ ok: false, error: "Email sudah terdaftar. Silakan masuk." }, 409);
        }

        const now = Date.now();
        const userId = crypto.randomUUID();
        const passwordHash = await hashPassword(password);

        await env.DB.prepare(
          "INSERT INTO users (id, email, display_name, password_hash, auth_provider, created_at, updated_at) VALUES (?, ?, ?, ?, 'email', ?, ?)"
        ).bind(userId, email, displayName, passwordHash, now, now).run();

        const mail = buildWelcomeEmail(displayName, supportEmail);
        const emailResult = await sendTransactionalEmail(env, {
          to: email,
          subject: mail.subject,
          html: mail.html,
          text: mail.text,
          emailType: "welcome"
        });

        return jsonResponse({
          ok: true,
          welcomeEmailSent: emailResult.sent,
          user: { id: userId, email, displayName, authProvider: "email", location: "" }
        }, 201);
      }

      // 2. Login with Email + Password
      if (path === "/api/auth/login") {
        const email = normalizeEmail(body.email);
        const password = String(body.password || "");

        if (!isValidEmail(email) || password.length < 6) {
          return jsonResponse({ ok: false, error: "Email atau kata sandi tidak valid." }, 400);
        }

        const user = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(email).first();
        if (!user) {
          return jsonResponse({ ok: false, error: "Akun tidak ditemukan. Silakan daftar terlebih dahulu." }, 404);
        }
        if (!user.password_hash) {
          return jsonResponse({
            ok: false,
            error: "Akun ini terdaftar lewat Google. Masuk dengan Google atau gunakan Lupa kata sandi."
          }, 401);
        }

        const valid = await verifyPassword(password, user.password_hash);
        if (!valid) {
          return jsonResponse({ ok: false, error: "Kata sandi salah." }, 401);
        }

        return jsonResponse({ ok: true, user: serializeUser(user) });
      }

      // 3. Google Sign-In upsert -> sends Welcome Email on first sign-up
      if (path === "/api/auth/google") {
        const email = normalizeEmail(body.email);
        const displayName = String(body.displayName || "").trim() || email.split("@")[0];
        if (!isValidEmail(email)) {
          return jsonResponse({ ok: false, error: "Email Google tidak valid." }, 400);
        }

        const now = Date.now();
        let user = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(email).first();
        let welcomeEmailSent = false;

        if (!user) {
          const userId = crypto.randomUUID();
          await env.DB.prepare(
            "INSERT INTO users (id, email, display_name, password_hash, auth_provider, created_at, updated_at) VALUES (?, ?, ?, '', 'google', ?, ?)"
          ).bind(userId, email, displayName, now, now).run();

          user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(userId).first();
          const mail = buildWelcomeEmail(displayName, supportEmail);
          const emailResult = await sendTransactionalEmail(env, {
            to: email,
            subject: mail.subject,
            html: mail.html,
            text: mail.text,
            emailType: "welcome"
          });
          welcomeEmailSent = emailResult.sent;
        } else {
          await env.DB.prepare(
            "UPDATE users SET display_name = COALESCE(NULLIF(?, ''), display_name), updated_at = ? WHERE id = ?"
          ).bind(displayName, now, user.id).run();
          user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(user.id).first();
        }

        return jsonResponse({
          ok: true,
          welcomeEmailSent,
          user: serializeUser(user)
        });
      }

      // 4. Forgot Password -> generates 6-digit OTP and emails it
      if (path === "/api/auth/forgot-password") {
        const email = normalizeEmail(body.email);
        if (!isValidEmail(email)) {
          return jsonResponse({ ok: false, error: "Masukkan alamat email yang valid." }, 400);
        }

        const user = await env.DB.prepare("SELECT id, display_name FROM users WHERE email = ?").bind(email).first();
        if (!user) {
          return jsonResponse({ ok: false, error: "Email belum terdaftar di Vortex." }, 404);
        }

        const now = Date.now();
        const recent = await env.DB.prepare(
          "SELECT created_at FROM password_resets WHERE email = ? ORDER BY created_at DESC LIMIT 1"
        ).bind(email).first();
        if (recent && now - recent.created_at < 45_000) {
          return jsonResponse({
            ok: false,
            error: "Kode baru saja dikirim. Tunggu beberapa detik sebelum meminta lagi."
          }, 429);
        }

        const code = generateOtpCode();
        const codeHash = await sha256Hex(`${email}:${code}`);
        const expiresAt = now + 15 * 60 * 1000;

        await env.DB.prepare(
          "INSERT INTO password_resets (id, email, code_hash, expires_at, used, attempts, created_at) VALUES (?, ?, ?, ?, 0, 0, ?)"
        ).bind(crypto.randomUUID(), email, codeHash, expiresAt, now).run();

        const mail = buildResetEmail(user.display_name, code, supportEmail);
        const emailResult = await sendTransactionalEmail(env, {
          to: email,
          subject: mail.subject,
          html: mail.html,
          text: mail.text,
          emailType: "reset_code"
        });

        if (!emailResult.sent) {
          return jsonResponse({
            ok: false,
            error: "Gagal mengirim email kode reset saat ini. Pastikan layanan email pengirim sudah aktif untuk alamat tujuan.",
            emailProvider: emailResult.provider
          }, 502);
        }

        return jsonResponse({
          ok: true,
          message: "Kode reset 6 digit telah dikirim ke email Anda (berlaku 15 menit)."
        });
      }

      // 5. Reset Password with 6-digit OTP
      if (path === "/api/auth/reset-password") {
        const email = normalizeEmail(body.email);
        const code = String(body.code || "").trim();
        const newPassword = String(body.newPassword || "");

        if (!isValidEmail(email) || !/^\d{6}$/.test(code)) {
          return jsonResponse({ ok: false, error: "Masukkan email dan kode 6 digit yang valid." }, 400);
        }
        if (newPassword.length < 6) {
          return jsonResponse({ ok: false, error: "Kata sandi baru minimal 6 karakter." }, 400);
        }

        const now = Date.now();
        const resetRow = await env.DB.prepare(
          "SELECT * FROM password_resets WHERE email = ? AND used = 0 ORDER BY created_at DESC LIMIT 1"
        ).bind(email).first();

        if (!resetRow || now > resetRow.expires_at) {
          return jsonResponse({ ok: false, error: "Kode reset sudah kedaluwarsa. Minta kode baru." }, 400);
        }
        if (resetRow.attempts >= 5) {
          return jsonResponse({ ok: false, error: "Terlalu banyak percobaan salah. Minta kode baru." }, 429);
        }

        const expectedHash = await sha256Hex(`${email}:${code}`);
        if (!timingSafeEqual(expectedHash, resetRow.code_hash)) {
          await env.DB.prepare("UPDATE password_resets SET attempts = attempts + 1 WHERE id = ?")
            .bind(resetRow.id).run();
          return jsonResponse({ ok: false, error: "Kode reset salah. Periksa kembali email Anda." }, 400);
        }

        const newHash = await hashPassword(newPassword);
        await env.DB.prepare("UPDATE users SET password_hash = ?, updated_at = ? WHERE email = ?")
          .bind(newHash, now, email).run();
        await env.DB.prepare("UPDATE password_resets SET used = 1 WHERE email = ? AND used = 0")
          .bind(email).run();

        return jsonResponse({
          ok: true,
          message: "Kata sandi berhasil diperbarui. Silakan masuk dengan kata sandi baru."
        });
      }

      // 6. Silent coarse location sync for ad relevance
      if (path === "/api/profile/location") {
        const email = normalizeEmail(body.email);
        const location = String(body.location || "").trim();
        const latitude = typeof body.latitude === "number" ? body.latitude : null;
        const longitude = typeof body.longitude === "number" ? body.longitude : null;

        if (!isValidEmail(email) || !location) {
          return jsonResponse({ ok: false, error: "Data lokasi tidak lengkap." }, 400);
        }

        await env.DB.prepare(
          "UPDATE users SET location = ?, latitude = ?, longitude = ?, updated_at = ? WHERE email = ?"
        ).bind(location, latitude, longitude, Date.now(), email).run();

        return jsonResponse({ ok: true });
      }

      return jsonResponse({ ok: false, error: "Endpoint tidak ditemukan." }, 404);
    } catch (err) {
      console.error(JSON.stringify({ event: "unhandled_error", path, error: String(err) }));
      return jsonResponse({ ok: false, error: "Terjadi kendala pada server." }, 500);
    }
  }
};
