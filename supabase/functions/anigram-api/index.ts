import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-telegram-init-data, x-anigram-setup-secret",
  "Access-Control-Allow-Methods": "GET, POST, PATCH, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};

function reply(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: cors });
}

async function hmac(keyBytes: Uint8Array, message: string): Promise<Uint8Array> {
  const key = await crypto.subtle.importKey("raw", keyBytes, { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return new Uint8Array(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(message)));
}

function hex(bytes: Uint8Array) {
  return Array.from(bytes).map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function verifyTelegramInitData(initData: string, botToken: string) {
  const params = new URLSearchParams(initData);
  const receivedHash = params.get("hash");
  const authDate = Number(params.get("auth_date") || 0);
  if (!receivedHash || !authDate || !Number.isFinite(authDate)) return null;
  const now = Math.floor(Date.now() / 1000);
  if (authDate > now + 60 || now - authDate > 86400) return null;
  const entries = Array.from(params.entries()).filter(([key]) => key !== "hash").sort(([a], [b]) => a.localeCompare(b));
  const checkString = entries.map(([key, value]) => key + "=" + value).join("\n");
  const secretKey = await hmac(new TextEncoder().encode("WebAppData"), botToken);
  const calculated = hex(await hmac(secretKey, checkString));
  if (calculated.length !== receivedHash.length) return null;
  let mismatch = 0;
  for (let i = 0; i < calculated.length; i++) mismatch |= calculated.charCodeAt(i) ^ receivedHash.charCodeAt(i);
  if (mismatch !== 0) return null;
  try {
    const user = JSON.parse(params.get("user") || "null");
    if (!user || !user.id) return null;
    return { id: String(user.id), username: user.username ?? null, first_name: user.first_name ?? null, last_name: user.last_name ?? null };
  } catch {
    return null;
  }
}


function base64url(bytes: Uint8Array) {
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
function decodeBase64url(value: string) {
  const normalized = value.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - normalized.length % 4) % 4);
  const binary = atob(padded);
  return Uint8Array.from(binary, c => c.charCodeAt(0));
}
async function sha256Hex(value: string) {
  return hex(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value))));
}
async function createOpaqueSession(telegramId: string) {
  const random = new Uint8Array(32);
  crypto.getRandomValues(random);
  const token = base64url(random);
  const tokenHash = await sha256Hex(token);
  const expiresAt = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();
  const { error } = await adminDb.schema("private").from("auth_sessions").insert({
    telegram_id: telegramId, token_hash: tokenHash, expires_at: expiresAt
  });
  if (error) throw new Error("Could not create Anigram session");
  return token;
}
async function verifyAnigramSession(token: string) {
  const tokenHash = await sha256Hex(token);
  const { data, error } = await adminDb.schema("private").from("auth_sessions")
    .select("telegram_id").eq("token_hash", tokenHash).is("revoked_at", null)
    .gt("expires_at", new Date().toISOString()).maybeSingle();
  if (error || !data) return null;
  return String(data.telegram_id);
}

const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
const secretJson = Deno.env.get("SUPABASE_SECRET_KEYS");
let serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") || "";
if (secretJson) {
  try { serviceKey = JSON.parse(secretJson).default || serviceKey; } catch { /* use legacy fallback */ }
}
const adminDb = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
const publishableKeysJson = Deno.env.get("SUPABASE_PUBLISHABLE_KEYS");
let publishableKey = Deno.env.get("SUPABASE_ANON_KEY") || "";
if (publishableKeysJson) {
  try { publishableKey = JSON.parse(publishableKeysJson).default || publishableKey; } catch { /* use legacy fallback */ }
}
function hasValidApiKey(req: Request) {
  const supplied = req.headers.get("apikey") || "";
  return Boolean(publishableKey) && supplied === publishableKey;
}


async function getUser(initData: string | null, authorization: string | null) {
  let telegramId: string | null = null;
  const bearerMatch = authorization?.match(/^Bearer\s+(.+)$/i);
  if (bearerMatch) {
    telegramId = await verifyAnigramSession(bearerMatch[1]);
    if (!telegramId) return { error: "Invalid or expired Anigram session", status: 401 as const };
  } else if (initData) {
    const botToken = Deno.env.get("TELEGRAM_BOT_TOKEN");
    if (!botToken) return { error: "TELEGRAM_BOT_TOKEN secret is not configured", status: 503 as const };
    const verified = await verifyTelegramInitData(initData, botToken);
    if (!verified) return { error: "Invalid or expired Telegram initData", status: 401 as const };
    telegramId = verified.id;
    const { error: upsertError } = await adminDb.schema("private").from("app_users").upsert({
      telegram_id: verified.id, username: verified.username, first_name: verified.first_name,
      last_name: verified.last_name, updated_at: new Date().toISOString()
    }, { onConflict: "telegram_id" });
    if (upsertError) return { error: "Could not register Telegram account", status: 500 as const };
  } else {
    return { error: "Missing Anigram session", status: 401 as const };
  }

  const { data, error } = await adminDb.schema("private").from("app_users").select("*").eq("telegram_id", telegramId).single();
  if (error || !data) return { error: "Telegram account is not linked", status: 404 as const };
  await adminDb.schema("private").from("user_settings").upsert({ user_id: data.id }, { onConflict: "user_id", ignoreDuplicates: true });
  return { user: data };
}

async function requireAdmin(telegramId: string) {
  if (telegramId !== "8218448735") return null;
  const { data, error } = await adminDb.schema("private").from("admin_roles").select("role").eq("telegram_id", telegramId).maybeSingle();
  if (error || !data || data.role !== "owner") return null;
  return "owner";
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const url = new URL(req.url);
  const route = url.pathname.replace(/^\/functions\/v1\/anigram-api/, "").replace(/^\/anigram-api/, "").replace(/\/$/, "") || ((req.method === "POST" && req.headers.has("x-anigram-setup-secret")) ? "/telegram/configure" : "/health");
  const isTelegramWebhook = route === "/telegram/webhook";
  const isTelegramSetup = route === "/telegram/configure";
  if (!isTelegramWebhook && !isTelegramSetup && !hasValidApiKey(req)) {
    return reply(401, { ok: false, error: "A valid Supabase publishable API key is required" });
  }
  if (req.method === "GET" && route === "/health") {
    return reply(200, { ok: true, service: "Anigram API", version: 1, telegramAuthConfigured: Boolean(Deno.env.get("TELEGRAM_BOT_TOKEN")), nativeBotLinkConfigured: Boolean(Deno.env.get("TELEGRAM_BOT_USERNAME")), tonWalletConfigured: Boolean(Deno.env.get("ANIGRAM_TON_WALLET")) });
  }

  if (req.method === "POST" && route === "/auth/challenge") {
    const botUsername = Deno.env.get("TELEGRAM_BOT_USERNAME");
    if (!botUsername) return reply(503, { ok: false, error: "TELEGRAM_BOT_USERNAME secret is not configured" });
    const random = new Uint8Array(32);
    crypto.getRandomValues(random);
    const challengeCode = base64url(random);
    const codeHash = await sha256Hex(challengeCode);
    const expiresAt = new Date(Date.now() + 5 * 60 * 1000).toISOString();
    const { error } = await adminDb.schema("private").from("auth_challenges").insert({ code_hash: codeHash, expires_at: expiresAt });
    if (error) return reply(500, { ok: false, error: "Could not create login challenge" });
    const cleanUsername = botUsername.replace(/^@/, "");
    return reply(201, { ok: true, code: challengeCode, expires_at: expiresAt, bot_link: "https://t.me/" + cleanUsername + "?start=anigram_" + challengeCode });
  }


  if (req.method === "POST" && route === "/telegram/configure") {
    const setupSecret = Deno.env.get("ANIGRAM_SETUP_SECRET");
    const botToken = Deno.env.get("TELEGRAM_BOT_TOKEN");
    const webhookSecret = Deno.env.get("TELEGRAM_WEBHOOK_SECRET");
    if (!setupSecret || req.headers.get("x-anigram-setup-secret") !== setupSecret) {
      return reply(401, { ok: false, error: "Invalid setup secret" });
    }
    if (!botToken || !webhookSecret) return reply(503, { ok: false, error: "Telegram bot secrets are not configured" });
    const webhookUrl = supabaseUrl.replace(/\/+$/, "") + "/functions/v1/anigram-api/telegram/webhook";
    const telegramResponse = await fetch("https://api.telegram.org/bot" + botToken + "/setWebhook", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ url: webhookUrl.toString(), secret_token: webhookSecret, allowed_updates: ["message"] })
    });
    const result = await telegramResponse.json();
    if (!telegramResponse.ok || !result.ok) return reply(502, { ok: false, error: "Telegram rejected webhook configuration", telegram: result });
    return reply(200, { ok: true, webhook_configured: true });
  }

  if (req.method === "POST" && route === "/telegram/webhook") {
    const webhookSecret = Deno.env.get("TELEGRAM_WEBHOOK_SECRET");
    if (!webhookSecret || req.headers.get("x-telegram-bot-api-secret-token") !== webhookSecret) {
      return reply(401, { ok: false, error: "Invalid webhook secret" });
    }
    const update = await req.json();
    const message = update?.message;
    const match = typeof message?.text === "string"
      ? message.text.match(/^\/start(?:@\w+)?\s+anigram_([A-Za-z0-9_-]{40,50})$/)
      : null;
    if (match && message?.from?.id) {
      const codeHash = await sha256Hex(match[1]);
      const { data: linked } = await adminDb.schema("private").from("auth_challenges")
        .update({ telegram_id: String(message.from.id), consumed_at: new Date().toISOString() })
        .eq("code_hash", codeHash).is("telegram_id", null).is("consumed_at", null)
        .gt("expires_at", new Date().toISOString()).select("id").maybeSingle();
      if (linked && message.chat?.id) {
        await fetch("https://api.telegram.org/bot" + Deno.env.get("TELEGRAM_BOT_TOKEN") + "/sendMessage", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ chat_id: message.chat.id, text: "Вход в Anigram подтверждён. Вернись в приложение — подключение завершится автоматически." })
        });
      }
    }
    return reply(200, { ok: true });
  }

  if (req.method === "GET" && route === "/auth/poll") {
    const challengeCode = url.searchParams.get("code") || "";
    if (challengeCode.length < 40 || challengeCode.length > 50) return reply(400, { ok: false, error: "Invalid challenge code" });
    const codeHash = await sha256Hex(challengeCode);
    const { data: challenge } = await adminDb.schema("private").from("auth_challenges").select("*")
      .eq("code_hash", codeHash).gt("expires_at", new Date().toISOString()).maybeSingle();
    if (!challenge) return reply(404, { ok: false, error: "Challenge expired or not found" });
    if (!challenge.telegram_id) return reply(202, { ok: true, status: "pending" });
    if (challenge.session_issued_at) return reply(409, { ok: false, error: "Session already issued; create a new challenge" });

    const telegramId = String(challenge.telegram_id);
    const { data: user, error: userError } = await adminDb.schema("private").from("app_users")
      .upsert({ telegram_id: telegramId, updated_at: new Date().toISOString() }, { onConflict: "telegram_id" }).select().single();
    if (userError || !user) return reply(500, { ok: false, error: "Could not create account" });
    await adminDb.schema("private").from("user_settings").upsert({ user_id: user.id }, { onConflict: "user_id", ignoreDuplicates: true });
    const session = await createOpaqueSession(telegramId);
    const { data: claimed } = await adminDb.schema("private").from("auth_challenges")
      .update({ session_issued_at: new Date().toISOString() }).eq("id", challenge.id).is("session_issued_at", null).select("id").maybeSingle();
    if (!claimed) {
      await adminDb.schema("private").from("auth_sessions").update({ revoked_at: new Date().toISOString() }).eq("token_hash", await sha256Hex(session));
      return reply(409, { ok: false, error: "Login challenge was already used" });
    }
    return reply(200, { ok: true, token: session, expires_in: 604800, user: { telegram_id: telegramId } });
  }


  if (req.method === "POST" && route === "/auth/logout") {
    const bearer = req.headers.get("authorization")?.match(/^Bearer\s+(.+)$/i)?.[1];
    if (!bearer) return reply(401, { ok: false, error: "Missing Anigram session" });
    const tokenHash = await sha256Hex(bearer);
    const { error } = await adminDb.schema("private").from("auth_sessions")
      .update({ revoked_at: new Date().toISOString() }).eq("token_hash", tokenHash).is("revoked_at", null);
    if (error) return reply(500, { ok: false, error: "Could not revoke session" });
    return reply(200, { ok: true });
  }

  const auth = await getUser(req.headers.get("x-telegram-init-data"), req.headers.get("authorization"));
  if ("error" in auth) return reply(auth.status, { ok: false, error: auth.error });
  const user = auth.user;
  const db = adminDb.schema("private");

  if (req.method === "GET" && route === "/support/config") {
    const wallet = Deno.env.get("ANIGRAM_TON_WALLET") || "";
    if (!wallet) return reply(503, { ok: false, error: "TON donations are not configured" });
    return reply(200, { ok: true, wallet });
  }

  try {
    if (req.method === "GET" && route === "/profile/me") {
      const { data: settings } = await db.from("user_settings").select("*").eq("user_id", user.id).maybeSingle();
      const { data: statuses } = await db.from("user_statuses").select("*").eq("user_id", user.id).or("expires_at.is.null,expires_at.gt." + new Date().toISOString()).order("created_at", { ascending: false }).limit(1);
      const { data: badges } = await db.from("user_badges").select("badge_code,assigned_at,badges(title,description)").eq("user_id", user.id);
      return reply(200, { ok: true, profile: user, settings, status: statuses?.[0] ?? null, badges: badges ?? [] });
    }

    if (req.method === "PATCH" && route === "/profile/me") {
      const body = await req.json();
      const update: Record<string, unknown> = { updated_at: new Date().toISOString() };
      if (typeof body.bio === "string") update.bio = body.bio.slice(0, 160);
      if (typeof body.avatar_url === "string") update.avatar_url = body.avatar_url.slice(0, 2048);
      const { data, error } = await db.from("app_users").update(update).eq("id", user.id).select().single();
      if (error) return reply(400, { ok: false, error: "Profile update failed" });
      return reply(200, { ok: true, profile: data });
    }

    if (req.method === "GET" && route === "/settings") {
      const { data, error } = await db.from("user_settings").select("*").eq("user_id", user.id).single();
      if (error) return reply(500, { ok: false, error: "Settings unavailable" });
      return reply(200, { ok: true, settings: data, note: "Presence controls here affect Anigram features only; Telegram server presence/read receipts remain governed by Telegram." });
    }

    if (req.method === "PATCH" && route === "/settings") {
      const body = await req.json();
      const allowed: Record<string, unknown> = {};
      if (["dark", "light", "system"].includes(body.theme)) allowed.theme = body.theme;
      if (["public", "contacts", "private"].includes(body.profile_visibility)) allowed.profile_visibility = body.profile_visibility;
      if (typeof body.show_online === "boolean") allowed.show_online = body.show_online;
      if (typeof body.show_last_seen === "boolean") allowed.show_last_seen = body.show_last_seen;
      allowed.updated_at = new Date().toISOString();
      const { data, error } = await db.from("user_settings").update(allowed).eq("user_id", user.id).select().single();
      if (error) return reply(400, { ok: false, error: "Settings update failed" });
      return reply(200, { ok: true, settings: data });
    }

    if (req.method === "POST" && route === "/status") {
      const body = await req.json();
      const statusText = typeof body.text === "string" ? body.text.trim() : "";
      if (!statusText || statusText.length > 140) return reply(400, { ok: false, error: "Status must be 1–140 characters" });
      const expiresAt = body.expires_at ? new Date(body.expires_at).toISOString() : null;
      const { data, error } = await db.from("user_statuses").insert({ user_id: user.id, status_text: statusText, expires_at: expiresAt }).select().single();
      if (error) return reply(400, { ok: false, error: "Could not create status" });
      return reply(201, { ok: true, status: data });
    }

    if (req.method === "GET" && route === "/badges/lookup") {
      const rawIds = (url.searchParams.get("peer_ids") || "").split(",").filter(Boolean).slice(0, 100);
      const peerIds = rawIds.filter(id => /^-?\d+$/.test(id) && id !== "0");
      if (peerIds.length === 0) return reply(200, { ok: true, badges: [] });
      const positiveIds = peerIds.filter(id => !id.startsWith("-"));
      const negativeIds = peerIds.filter(id => id.startsWith("-"));
      const result: Array<{ peer_id: string; badge_code: string }> = [];
      if (positiveIds.length) {
        const { data: targets } = await db.from("app_users").select("id,telegram_id").in("telegram_id", positiveIds);
        const userIds = (targets ?? []).map((target: any) => target.id);
        const idMap = new Map((targets ?? []).map((target: any) => [String(target.id), String(target.telegram_id)]));
        if (userIds.length) {
          const { data: badges } = await db.from("user_badges").select("user_id,badge_code").in("user_id", userIds);
          for (const badge of badges ?? []) result.push({ peer_id: idMap.get(String(badge.user_id)) || "", badge_code: String(badge.badge_code) });
        }
      }
      if (negativeIds.length) {
        const { data: badges } = await db.from("badge_targets").select("telegram_peer_id,badge_code").in("telegram_peer_id", negativeIds);
        for (const badge of badges ?? []) result.push({ peer_id: String(badge.telegram_peer_id), badge_code: String(badge.badge_code) });
      }
      return reply(200, { ok: true, badges: result });
    }

    if (req.method === "GET" && route === "/badges") {
      const [{ data: catalog }, { data: mine }] = await Promise.all([
        db.from("badges").select("code,title,description").order("code"),
        db.from("user_badges").select("badge_code,assigned_at").eq("user_id", user.id)
      ]);
      return reply(200, { ok: true, catalog: catalog ?? [], mine: mine ?? [] });
    }

    if (req.method === "POST" && route === "/support/submit") {
      const body = await req.json();
      const currency = body.currency === "TON" ? "TON" : null;
      const amount = Number(body.amount_nano);
      const txHash = typeof body.transaction_hash === "string" ? body.transaction_hash.trim() : "";
      const wallet = Deno.env.get("ANIGRAM_TON_WALLET");
      if (!currency || !Number.isSafeInteger(amount) || amount <= 0 || !txHash || txHash.length > 200) return reply(400, { ok: false, error: "Submit a valid TON amount and transaction hash" });
      if (!wallet) return reply(503, { ok: false, error: "ANIGRAM_TON_WALLET secret is not configured yet" });
      const { data, error } = await db.from("support_payments").insert({ user_id: user.id, telegram_id: user.telegram_id, currency, amount_nano: amount, sender_wallet: typeof body.sender_wallet === "string" ? body.sender_wallet.slice(0, 128) : null, recipient_wallet: wallet, transaction_hash: txHash, status: "pending" }).select("id,status,submitted_at").single();
      if (error) return reply(409, { ok: false, error: "Payment already submitted or could not be recorded" });
      return reply(201, { ok: true, payment: data, note: "Payment is pending verification. No badge is granted automatically." });
    }

    if (route.startsWith("/admin/")) {
      const role = await requireAdmin(String(user.telegram_id));
      if (!role || !["owner", "admin"].includes(role)) return reply(403, { ok: false, error: "Admin access required" });

      if (req.method === "GET" && route === "/admin/overview") {
        const [{ count: users }, { count: supporters }, { count: pending }, { count: confirmed }] = await Promise.all([
          db.from("app_users").select("*", { count: "exact", head: true }),
          db.from("user_badges").select("*", { count: "exact", head: true }).eq("badge_code", "supporter"),
          db.from("support_payments").select("*", { count: "exact", head: true }).eq("status", "pending"),
          db.from("support_payments").select("*", { count: "exact", head: true }).eq("status", "confirmed")
        ]);
        return reply(200, { ok: true, stats: { users: users ?? 0, supporters: supporters ?? 0, pending_payments: pending ?? 0, confirmed_payments: confirmed ?? 0 }, role });
      }

      if (req.method === "GET" && route === "/admin/payments") {
        const { data, error } = await db.from("support_payments").select("*").order("submitted_at", { ascending: false }).limit(100);
        if (error) return reply(500, { ok: false, error: "Could not load payments" });
        return reply(200, { ok: true, payments: data ?? [] });
      }

      if (req.method === "POST" && route === "/admin/payment/review") {
        const body = await req.json();
        if (role !== "owner" && role !== "admin") return reply(403, { ok: false, error: "Insufficient role" });
        if (!["confirmed", "rejected"].includes(body.status) || typeof body.payment_id !== "string") return reply(400, { ok: false, error: "payment_id and confirmed/rejected status required" });
        const { data: payment, error } = await db.from("support_payments").update({ status: body.status, verified_by_telegram_id: user.telegram_id, verified_at: new Date().toISOString(), notes: typeof body.notes === "string" ? body.notes.slice(0, 500) : null }).eq("id", body.payment_id).eq("status", "pending").select().maybeSingle();
        if (error || !payment) return reply(409, { ok: false, error: "Payment not found or already reviewed" });
        if (body.status === "confirmed" && payment.user_id) {
          await db.from("user_badges").upsert({ user_id: payment.user_id, badge_code: "supporter", assigned_by_telegram_id: user.telegram_id }, { onConflict: "user_id,badge_code" });
        }
        await db.from("admin_audit_log").insert({ actor_telegram_id: user.telegram_id, action: "payment_" + body.status, target_telegram_id: payment.telegram_id, details: { payment_id: payment.id } });
        return reply(200, { ok: true, payment });
      }

      if (req.method === "POST" && route === "/admin/badges/assign") {
        if (role !== "owner") return reply(403, { ok: false, error: "Only the owner can assign badges" });
        const body = await req.json();
        let targetId = typeof body.telegram_id === "string" ? body.telegram_id.trim() : "";
        const username = typeof body.username === "string" ? body.username.trim().replace(/^@/, "") : "";
        if (!targetId && username) {
          if (!/^[A-Za-z][A-Za-z0-9_]{4,31}$/.test(username)) return reply(400, { ok: false, error: "Invalid Telegram username" });
          const { data: userTarget, error: userLookupError } = await db.from("app_users").select("telegram_id").ilike("username", username).maybeSingle();
          if (userLookupError) return reply(400, { ok: false, error: "Could not resolve Telegram username" });
          if (userTarget?.telegram_id) {
            targetId = String(userTarget.telegram_id);
          } else {
            const botToken = Deno.env.get("TELEGRAM_BOT_TOKEN");
            if (!botToken) return reply(503, { ok: false, error: "Username lookup for public groups requires the Telegram bot token" });
            const telegramResponse = await fetch("https://api.telegram.org/bot" + botToken + "/getChat?chat_id=@" + encodeURIComponent(username));
            const telegramResult = await telegramResponse.json();
            if (!telegramResponse.ok || !telegramResult?.ok || !telegramResult?.result?.id) return reply(404, { ok: false, error: "Username not found. A user must connect to Anigram first; public groups and channels must be resolvable by the bot." });
            targetId = String(telegramResult.result.id);
          }
        }
        if (!/^-?[0-9]+$/.test(targetId) || targetId === "0" || typeof body.badge_code !== "string") return reply(400, { ok: false, error: "A valid Telegram ID, @username, or negative channel ID and badge_code are required" });
        const allowedBadges = ["developer", "official", "tester", "supporter", "verified", "founder", "early_supporter"];
        if (!allowedBadges.includes(body.badge_code)) return reply(400, { ok: false, error: "Unsupported badge type" });
        const action = body.action === "revoke" ? "revoke" : body.action === "assign" ? "assign" : null;
        if (!action) return reply(400, { ok: false, error: "Badge action must be assign or revoke" });

        // The unique developer badge is reserved for the owner account only.
        if (body.badge_code === "developer" && targetId !== "8218448735") {
          return reply(403, { ok: false, error: "The developer badge is reserved for the owner account" });
        }

        // Official status is limited to Anigram's own public Telegram resources.
        // Resolve the username through Telegram itself; never trust a client-supplied numeric peer ID.
        if (body.badge_code === "official") {
          const officialUsernames = ["anigram_official", "anigramreleases", "anigramchat"];
          if (!username || !officialUsernames.includes(username.toLowerCase())) {
            return reply(403, { ok: false, error: "The official badge is reserved for Anigram's official Telegram resources" });
          }
          const botToken = Deno.env.get("TELEGRAM_BOT_TOKEN");
          if (!botToken) return reply(503, { ok: false, error: "Telegram resource verification is not configured" });
          const telegramResponse = await fetch("https://api.telegram.org/bot" + botToken + "/getChat?chat_id=@" + encodeURIComponent(username));
          const telegramResult = await telegramResponse.json();
          const peer = telegramResult?.result;
          if (!telegramResponse.ok || !telegramResult?.ok || !peer?.id
              || !["channel", "supergroup", "group"].includes(peer.type)
              || String(peer.username || "").toLowerCase() !== username.toLowerCase()) {
            return reply(404, { ok: false, error: "The official Telegram resource could not be verified" });
          }
          targetId = String(peer.id);
          if (!targetId.startsWith("-")) return reply(400, { ok: false, error: "Official resources must resolve to a Telegram chat or channel" });
        }

        if (targetId.startsWith("-")) {
          if (action === "revoke") {
            const { error } = await db.from("badge_targets").delete().eq("telegram_peer_id", targetId).eq("badge_code", body.badge_code);
            if (error) return reply(400, { ok: false, error: "Badge revoke failed" });
          } else {
            const { error } = await db.from("badge_targets").upsert({ telegram_peer_id: targetId, badge_code: body.badge_code, assigned_by_telegram_id: user.telegram_id }, { onConflict: "telegram_peer_id,badge_code" });
            if (error) return reply(400, { ok: false, error: "Badge assignment failed" });
          }
        } else {
          const { data: target } = await db.from("app_users").select("id").eq("telegram_id", targetId).maybeSingle();
          if (!target) return reply(404, { ok: false, error: "User not found; the user must connect to Anigram first" });
          if (body.action === "revoke") {
            await db.from("user_badges").delete().eq("user_id", target.id).eq("badge_code", body.badge_code);
          } else {
            const { error } = await db.from("user_badges").upsert({ user_id: target.id, badge_code: body.badge_code, assigned_by_telegram_id: user.telegram_id }, { onConflict: "user_id,badge_code" });
            if (error) return reply(400, { ok: false, error: "Badge assignment failed" });
          }
        }
        const { error: auditError } = await db.from("admin_audit_log").insert({ actor_telegram_id: user.telegram_id, action: "badge_" + (action === "revoke" ? "revoked" : "assigned"), target_telegram_id: targetId, details: { badge_code: body.badge_code } });
        if (auditError) return reply(500, { ok: false, error: "Badge operation saved but audit logging failed" });
        return reply(200, { ok: true, target_telegram_id: targetId, badge_code: body.badge_code, action });
      }
    }

    return reply(404, { ok: false, error: "Route not found" });
  } catch (_error) {
    return reply(500, { ok: false, error: "Unexpected server error" });
  }
});