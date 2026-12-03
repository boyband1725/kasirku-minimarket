import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function reply(body: Record<string, unknown>, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json; charset=utf-8" },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return reply({ success: false, error: "Gunakan metode POST." }, 405);

  let createdUserId: string | null = null;
  try {
    const authorization = req.headers.get("Authorization") || "";
    if (!authorization.startsWith("Bearer ")) {
      return reply({ success: false, error: "Sesi admin tidak ditemukan. Silakan login ulang." }, 401);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !anonKey || !serviceRoleKey) {
      return reply({ success: false, error: "Konfigurasi server Supabase belum lengkap." }, 500);
    }

    // Validate the caller's JWT; never trust a role or store ID sent by the browser.
    const token = authorization.slice("Bearer ".length);
    const authClient = createClient(supabaseUrl, anonKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await authClient.auth.getUser(token);
    if (authError || !authData.user) {
      return reply({ success: false, error: "Sesi admin tidak valid. Silakan login ulang." }, 401);
    }

    const body = await req.json();
    const name = String(body?.name || "").trim().replace(/\s+/g, " ");
    const loginId = String(body?.login_id || "").trim();
    const email = String(body?.email || "").trim().toLowerCase();
    const password = String(body?.password || "");
    const requestedRole = String(body?.role || "kasir").trim().toLowerCase();
    if (name.length < 2 || name.length > 80) {
      return reply({ success: false, error: "Nama harus terdiri dari 2 sampai 80 karakter." }, 400);
    }
    if (!/^[A-Za-z0-9][A-Za-z0-9._-]{2,29}$/.test(loginId)) {\n      return reply({ success: false, error: "ID pengguna harus 3–30 karakter: huruf, angka, titik, garis bawah, atau tanda hubung." }, 400);\n    }\n    if (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      return reply({ success: false, error: "Format email tidak valid." }, 400);
    }
    if (password.length < 10 || password.length > 72) {
      return reply({ success: false, error: "Password harus 10 sampai 72 karakter." }, 400);
    }
    if (!["kasir", "admin"].includes(requestedRole)) {
      return reply({ success: false, error: "Peran yang dipilih tidak diizinkan." }, 400);
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: membership, error: membershipError } = await adminClient
      .from("store_members")
      .select("store_id, role")
      .eq("user_id", authData.user.id)
      .limit(1)
      .maybeSingle();

    if (membershipError) {
      return reply({ success: false, error: "Gagal membaca keanggotaan akun " + String(authData.user.email || "") + " (" + authData.user.id + "): " + membershipError.message }, 500);
    }
    if (!membership) {
      return reply({ success: false, error: "Akun login " + String(authData.user.email || "") + " (" + authData.user.id + ") belum ditemukan di store_members." }, 403);
    }

    const callerRole = String(membership.role || "").toLowerCase();
    if (!["owner", "admin", "administrator", "superadmin", "pemilik"].includes(callerRole)) {
      return reply({ success: false, error: "Hanya admin toko yang dapat membuat akun pengguna." }, 403);
    }
    if (requestedRole === "admin" && callerRole !== "owner" && callerRole !== "pemilik") {
      return reply({ success: false, error: "Hanya Pemilik toko yang boleh membuat Administrator baru." }, 403);
    }
    if (authData.user.email?.toLowerCase() === email) {
      return reply({ success: false, error: "Email tersebut sedang digunakan oleh akun admin ini." }, 409);
    }

    const existingUsers = await adminClient.auth.admin.listUsers({ page: 1, perPage: 1000 });\n    if (existingUsers.error) return reply({ success: false, error: "Gagal memeriksa ID pengguna." }, 500);\n    if (existingUsers.data.users.some(u => String(u.user_metadata?.login_id || "").toLowerCase() === loginId.toLowerCase())) return reply({ success: false, error: "ID pengguna sudah digunakan. Pilih ID lain." }, 409);\n\n    // Create an immediately usable account. Password is sent only to Supabase Auth
    // and is never written to application tables, logs, or returned to the browser.
    const { data: created, error: createError } = await adminClient.auth.admin.createUser({
      email,
      password,
      email_confirm: true,
      user_metadata: { name, full_name: name, login_id: loginId, app: "SeaMart POS", created_by: authData.user.id },
    });
    if (createError || !created.user) {
      const message = createError?.message || "Supabase Auth gagal membuat akun.";
      const duplicate = /already|registered|exists/i.test(message);
      return reply({ success: false, error: duplicate ? "Email sudah terdaftar. Gunakan email lain." : message }, duplicate ? 409 : 400);
    }
    createdUserId = created.user.id;

    // The store_members database constraint uses the canonical role "cashier".
    // Keep the UI/API label "kasir", but store the database value expected by the constraint.
    const databaseRole = requestedRole === "kasir" ? "cashier" : "admin";
    const { error: insertError } = await adminClient.from("store_members").insert({
      store_id: membership.store_id,
      user_id: created.user.id,
      role: databaseRole,
    });

    if (insertError) {
      // Roll back the Auth user if store membership cannot be created.
      await adminClient.auth.admin.deleteUser(created.user.id);
      createdUserId = null;
      return reply({ success: false, error: "Akun login dibuat tetapi gagal didaftarkan ke toko. Pembuatan dibatalkan: " + insertError.message }, 500);
    }

    return reply({
      success: true,
      user: { id: created.user.id, email, name, login_id: loginId, role: requestedRole },
    }, 201);
  } catch (error) {
    // Do not log request bodies or passwords.
    console.error("admin-create-user failed:", error instanceof Error ? error.message : "unknown error");
    return reply({ success: false, error: "Terjadi kesalahan server saat membuat akun. Coba lagi." }, 500);
  }
});
