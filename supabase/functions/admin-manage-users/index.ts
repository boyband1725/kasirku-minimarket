// SeaMart admin user management function - deployment trigger after access token setup.
import { createClient } from "npm:@supabase/supabase-js@2";
const corsHeaders={"Access-Control-Allow-Origin":"*","Access-Control-Allow-Headers":"authorization, x-client-info, apikey, content-type","Access-Control-Allow-Methods":"POST, OPTIONS"};
function reply(body:Record<string,unknown>,status=200){return new Response(JSON.stringify(body),{status,headers:{...corsHeaders,"Content-Type":"application/json; charset=utf-8"}});}
Deno.serve(async(req:Request)=>{
 if(req.method==="OPTIONS")return new Response("ok",{headers:corsHeaders});
 if(req.method!=="POST")return reply({success:false,error:"Gunakan metode POST."},405);
 try{
  const url=Deno.env.get("SUPABASE_URL"),anon=Deno.env.get("SUPABASE_ANON_KEY"),service=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url||!anon||!service)return reply({success:false,error:"Konfigurasi server Supabase belum lengkap."},500);
  const body=await req.json();
  const action=String(body?.action||"list");
  // Login by public SeaMart ID: resolve the ID server-side, never expose the account email.
  if(action==="login_by_id"){
   const loginId=String(body?.login_id||"").trim().toLowerCase(),password=String(body?.password||"");
   if(!/^[a-z0-9][a-z0-9._-]{2,29}$/.test(loginId)||!password)return reply({success:false,error:"ID pengguna atau password tidak valid."},400);
   const admin=createClient(url,service,{auth:{persistSession:false,autoRefreshToken:false}});
   const listed=await admin.auth.admin.listUsers({page:1,perPage:1000});
   if(listed.error)return reply({success:false,error:"Gagal memverifikasi ID pengguna."},500);
   const matches=listed.data.users.filter(u=>String(u.user_metadata?.login_id||"").trim().toLowerCase()===loginId);
   if(matches.length!==1||!matches[0].email)return reply({success:false,error:"ID pengguna tidak ditemukan atau belum diatur."},401);
   const authClient=createClient(url,anon,{auth:{persistSession:false,autoRefreshToken:false}});
   const signed=await authClient.auth.signInWithPassword({email:matches[0].email,password});
   if(signed.error||!signed.data.session||!signed.data.user)return reply({success:false,error:"ID pengguna atau password salah."},401);
   return reply({success:true,session:signed.data.session,user:{id:signed.data.user.id,email:signed.data.user.email}});
  }
  const auth=req.headers.get("Authorization")||"";
  if(!auth.startsWith("Bearer "))return reply({success:false,error:"Sesi admin tidak ditemukan. Login ulang."},401);
  const authClient=createClient(url,anon,{auth:{persistSession:false,autoRefreshToken:false}});
  const {data:authData,error:authError}=await authClient.auth.getUser(auth.slice(7));
  if(authError||!authData.user)return reply({success:false,error:"Sesi admin tidak valid. Login ulang."},401);
  const admin=createClient(url,service,{auth:{persistSession:false,autoRefreshToken:false}});
  const {data:membership,error:memberError}=await admin.from("store_members").select("store_id,role").eq("user_id",authData.user.id).limit(1).maybeSingle();
  if(memberError)return reply({success:false,error:"Gagal membaca keanggotaan akun "+String(authData.user.email||"")+" ("+authData.user.id+"): "+memberError.message},500); if(!membership)return reply({success:false,error:"Akun login "+String(authData.user.email||"")+" ("+authData.user.id+") belum ditemukan di store_members."},403);
  const callerRole=String(membership.role||"").toLowerCase();
  if(!["owner","pemilik","admin","administrator","superadmin"].includes(callerRole))return reply({success:false,error:"Hanya Admin/Pemilik yang dapat mengelola pengguna."},403);
  const {data:members,error:listError}=await admin.from("store_members").select("user_id,role").eq("store_id",membership.store_id);
  if(listError)return reply({success:false,error:"Gagal membaca anggota toko: "+listError.message},500);
  if(action==="list"){
   const result=await admin.auth.admin.listUsers({page:1,perPage:1000});
   if(result.error)return reply({success:false,error:"Gagal membaca akun login: "+result.error.message},500);
   const map=new Map(result.data.users.map(u=>[u.id,u]));
   return reply({success:true,users:(members||[]).map(m=>{const u=map.get(m.user_id);return {id:m.user_id,role:m.role,email:u?.email||"",name:String(u?.user_metadata?.name||u?.user_metadata?.full_name||""),login_id:String(u?.user_metadata?.login_id||"")};})});
  }
  if(action!=="update")return reply({success:false,error:"Aksi tidak dikenal."},400);
  const id=String(body?.user_id||""),name=String(body?.name||"").trim().replace(/\s+/g," "),email=String(body?.email||"").trim().toLowerCase(),loginId=String(body?.login_id||"").trim(),role=String(body?.role||"kasir").toLowerCase();
  const target=(members||[]).find(m=>m.user_id===id);
  if(!target)return reply({success:false,error:"Pengguna tidak ditemukan di toko ini."},404);
  if(id===authData.user.id)return reply({success:false,error:"Gunakan menu Akun Saya untuk mengubah akun sendiri."},400);
  if(String(target.role).toLowerCase()==="owner")return reply({success:false,error:"Data Pemilik tidak dapat diubah dari menu ini."},403);
  if(target.role==="admin"&&!["owner","pemilik"].includes(callerRole))return reply({success:false,error:"Hanya Pemilik yang dapat mengubah Administrator."},403);
  if(!/^[A-Za-z0-9][A-Za-z0-9._-]{2,29}$/.test(loginId))return reply({success:false,error:"ID pengguna harus 3–30 karakter."},400);
  const allUsers=await admin.auth.admin.listUsers({page:1,perPage:1000});
  if(allUsers.error)return reply({success:false,error:"Gagal memeriksa ID pengguna."},500);
  if(allUsers.data.users.some(u=>u.id!==id&&String(u.user_metadata?.login_id||"").toLowerCase()===loginId.toLowerCase()))return reply({success:false,error:"ID pengguna sudah digunakan."},409);
  if(name.length<2||name.length>80)return reply({success:false,error:"Nama harus 2–80 karakter."},400);
  if(email.length>254||!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))return reply({success:false,error:"Format email tidak valid."},400);
  if(!["kasir","admin"].includes(role))return reply({success:false,error:"Peran tidak valid."},400);
  if(role==="admin"&&!["owner","pemilik"].includes(callerRole))return reply({success:false,error:"Hanya Pemilik yang dapat menetapkan Administrator."},403);
  const {data:updated,error:updateError}=await admin.auth.admin.updateUserById(id,{email,email_confirm:true,user_metadata:{name,full_name:name,login_id:loginId,app:"SeaMart POS"}});
  if(updateError)return reply({success:false,error:"Gagal mengubah identitas: "+updateError.message},400);
  // UI/API memakai label "kasir", sedangkan constraint store_members mewajibkan nilai database "cashier".
  const databaseRole=role==="kasir"?"cashier":"admin";
  const {error:roleError}=await admin.from("store_members").update({role:databaseRole}).eq("store_id",membership.store_id).eq("user_id",id);
  if(roleError)return reply({success:false,error:"Identitas berubah, tetapi peran gagal disimpan: "+roleError.message},500);
  return reply({success:true,user:{id,email:updated.user?.email||email,name,login_id:loginId,role}});
 }catch(e){console.error("admin-manage-users failed:",e instanceof Error?e.message:"unknown");return reply({success:false,error:"Terjadi kesalahan server saat mengelola pengguna."},500);}
});