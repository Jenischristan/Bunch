// Drains mute-aware push_notification_jobs through FCM HTTP v1.
// Configure the `FCM_SERVICE_ACCOUNT_JSON` secret (Firebase service account JSON) and schedule
// this function (e.g. Supabase cron every minute) or invoke it from a Database Webhook.
//
// Local dev without FCM credentials returns 200 with `skipped` and leaves jobs pending.

type Job = {
  id: string
  message_id: string | null
  support_message_id: string | null
  chat_id: string | null
  user_id: string
  device_key: string
  fcm_token: string
  title: string
  body: string
  sender_name: string
  attempts: number
  is_group: boolean
  is_support: boolean
}

type ServiceAccount = {
  project_id: string
  client_email: string
  private_key: string
}

const encoder = new TextEncoder()
const MAX_ATTEMPTS = 5
let cachedToken: { value: string; expiresAtMs: number; clientEmail: string } | null = null

function jsonResponse(payload: unknown, status = 200): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { "Content-Type": "application/json" },
  })
}

function timingSafeEqual(a: string, b: string): boolean {
  const bytesA = encoder.encode(a)
  const bytesB = encoder.encode(b)
  if (bytesA.length !== bytesB.length) return false
  let diff = 0
  for (let i = 0; i < bytesA.length; i++) diff |= bytesA[i] ^ bytesB[i]
  return diff === 0
}

function isAuthorized(req: Request, serviceKey: string): boolean {
  const auth = req.headers.get("authorization") ?? req.headers.get("Authorization") ?? ""
  const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : ""
  if (!token) return false
  const dispatchSecret = Deno.env.get("PUSH_DISPATCH_SECRET") ?? ""
  if (dispatchSecret && timingSafeEqual(token, dispatchSecret)) return true
  return timingSafeEqual(token, serviceKey)
}

function base64Url(bytes: Uint8Array): string {
  let binary = ""
  for (const b of bytes) binary += String.fromCharCode(b)
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "")
}

async function fcmAccessToken(sa: ServiceAccount): Promise<string> {
  const nowMs = Date.now()
  if (
    cachedToken &&
    cachedToken.clientEmail === sa.client_email &&
    cachedToken.expiresAtMs - 60_000 > nowMs
  ) {
    return cachedToken.value
  }
  const now = Math.floor(nowMs / 1000)
  const header = base64Url(encoder.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })))
  const claims = base64Url(encoder.encode(JSON.stringify({
    iss: sa.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  })))
  const signingInput = `${header}.${claims}`
  const pem = sa.private_key
    .replace(/\\n/g, "\n")
    .replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----/g, "")
    .replace(/\s/g, "")
  const keyBytes = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0))
  const key = await crypto.subtle.importKey(
    "pkcs8",
    keyBytes,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  )
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    encoder.encode(signingInput),
  )
  const assertion = `${signingInput}.${base64Url(new Uint8Array(signature))}`
  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  })
  if (!response.ok) {
    throw new Error(`OAuth token failed (${response.status}): ${await response.text()}`)
  }
  const json = await response.json()
  const expiresInSec = Number(json.expires_in) || 3600
  cachedToken = {
    value: json.access_token,
    expiresAtMs: nowMs + expiresInSec * 1000,
    clientEmail: sa.client_email,
  }
  return cachedToken.value
}

async function sendFcm(token: string, job: Job, accessToken: string, projectId: string) {
  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        validate_only: false,
        message: {
          token,
          // Data-only: Android always hands the message to BunchMessagingService, so
          // PushPolicy (foreground/mute switches) and the per-chat deep link apply in
          // every app state, including background and killed.
          data: {
            message_id: job.message_id ?? job.support_message_id ?? "",
            chat_id: job.chat_id ?? "support",
            chat_name: job.title,
            title: job.title,
            sender_name: job.sender_name,
            is_group: String(job.is_group),
            is_support: String(job.is_support),
            body: job.body,
          },
          android: {
            priority: "high",
            ttl: "2419200s",
          },
        },
      }),
    },
  )
  if (!response.ok) {
    throw new Error(`FCM ${response.status}: ${await response.text()}`)
  }
}

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405)
  }

  const secret = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON")
  const supabaseUrl = Deno.env.get("SUPABASE_URL")
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")
  if (!supabaseUrl || !serviceKey) {
    return jsonResponse({ error: "Supabase service credentials missing" }, 500)
  }
  if (!isAuthorized(req, serviceKey)) {
    return jsonResponse({ error: "Unauthorized" }, 401)
  }

  const headers = {
    apikey: serviceKey,
    Authorization: `Bearer ${serviceKey}`,
    "Content-Type": "application/json",
  }

  if (!secret) {
    return jsonResponse({ skipped: "FCM_SERVICE_ACCOUNT_JSON not configured" })
  }

  let sa: ServiceAccount
  try {
    sa = JSON.parse(secret)
    if (!sa.project_id || !sa.client_email || !sa.private_key) throw new Error("Incomplete service account")
  } catch (e) {
    return jsonResponse({ error: `Invalid FCM_SERVICE_ACCOUNT_JSON: ${String(e)}` }, 500)
  }

  // Atomically claim pending jobs via FOR UPDATE SKIP LOCKED so concurrent
  // triggers never send duplicate pushes.
  const claimRes = await fetch(`${supabaseUrl}/rest/v1/rpc/claim_push_jobs`, {
    method: "POST",
    headers,
    body: JSON.stringify({ p_limit: 100 }),
  })
  if (!claimRes.ok) {
    return jsonResponse({ error: await claimRes.text() }, 500)
  }
  const jobs = (await claimRes.json()) as Job[]
  if (jobs.length === 0) {
    return jsonResponse({ sent: 0, failed: 0 })
  }

  let accessToken: string
  try {
    accessToken = await fcmAccessToken(sa)
  } catch (e) {
    const errText = String(e).slice(0, 400)
    await Promise.all(jobs.map((job) =>
      fetch(`${supabaseUrl}/rest/v1/push_notification_jobs?id=eq.${job.id}`, {
        method: "PATCH",
        headers,
        body: JSON.stringify({
          status: job.attempts + 1 >= MAX_ATTEMPTS ? "failed" : "pending",
          locked_at: null,
          attempts: job.attempts + 1,
          last_error: errText,
        }),
      }).catch(() => {})
    ))
    return jsonResponse({ error: errText }, 502)
  }

  let sent = 0
  let failed = 0
  for (const job of jobs) {
    try {
      await sendFcm(job.fcm_token, job, accessToken, sa.project_id)
      sent++
      const okPatch = await fetch(`${supabaseUrl}/rest/v1/push_notification_jobs?id=eq.${job.id}`, {
        method: "PATCH",
        headers,
        body: JSON.stringify({
          status: "sent",
          locked_at: null,
          sent_at: new Date().toISOString(),
          last_error: null,
        }),
      })
      if (!okPatch.ok) {
        console.error(`Failed to mark push job ${job.id} sent: ${okPatch.status}`)
      }
    } catch (e) {
      failed++
      const message = String(e).slice(0, 400)
      const isInvalidToken = message.includes("UNREGISTERED") ||
        message.includes("Requested entity was not found") ||
        message.includes("Invalid registration token") ||
        message.includes("INVALID_ARGUMENT")
      const nextAttempts = job.attempts + 1
      const terminal = isInvalidToken || nextAttempts >= MAX_ATTEMPTS
      const failPatch = await fetch(`${supabaseUrl}/rest/v1/push_notification_jobs?id=eq.${job.id}`, {
        method: "PATCH",
        headers,
        body: JSON.stringify({
          status: terminal ? "failed" : "pending",
          locked_at: null,
          attempts: nextAttempts,
          last_error: message,
        }),
      })
      if (!failPatch.ok) {
        console.error(`Failed to update failed push job ${job.id}: ${failPatch.status}`)
      }
      if (isInvalidToken) {
        // Clear dead tokens so they don't block future pushes for this device.
        await fetch(
          `${supabaseUrl}/rest/v1/user_devices?user_id=eq.${job.user_id}&device_key=eq.${encodeURIComponent(job.device_key)}`,
          { method: "PATCH", headers, body: JSON.stringify({ fcm_token: null }) },
        ).catch(() => {})
      }
    }
  }
  return jsonResponse({ sent, failed })
})
