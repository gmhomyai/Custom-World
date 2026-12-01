# อัปเดตลิงก์ Karaoke Quick Tunnel

สคริปต์นี้ใช้กับเครื่องเซิร์ฟเวอร์ 105 และจะอัปเดต `server-config.json` ให้ APK อ่านลิงก์ล่าสุดจาก raw GitHub

## ใช้งาน

ต้องเปิดเว็บ Karaoke ที่ `http://127.0.0.1:8787` ก่อน แล้วรันจาก root ของ repo:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\karaoke-player\start-online.ps1
```

หรือดับเบิลคลิก `karaoke-player\start-online.bat` สคริปต์จะจับ `https://<name>.trycloudflare.com` จาก output ของ cloudflared แล้วทำสิ่งต่อไปนี้:

1. เขียน `onlineUrl` เป็น `https://<name>.trycloudflare.com/karaoke-player/`
2. ตรวจ JSON ด้วย `ConvertFrom-Json` ก่อนเขียนไฟล์
3. `git add` เฉพาะ `server-config.json`
4. commit ด้วยข้อความ `Update online tunnel URL`
5. push ไป `origin main`

ทดสอบโดยไม่เขียนไฟล์หรือ push:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\karaoke-player\update-tunnel-config.ps1 `
  -RepoRoot . -TunnelUrl https://example.trycloudflare.com -DryRun
```

หากเว็บเซิร์ฟเวอร์อยู่ในโฟลเดอร์อื่นและต้องการให้สคริปต์ช่วยเปิด Node ด้วย ให้ใช้:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\karaoke-player\start-online.ps1 `
  -StartServer -ServerRoot 'C:\path\to\karaoke-player'
```

> ถ้า `server.mjs` ของเว็บมีการเริ่ม cloudflared เองอยู่แล้ว อย่าใช้ `-StartServer` ร่วมกับ launcher ที่เริ่ม tunnel ซ้ำ ให้เปิดเว็บด้วยวิธีเดิม แล้วใช้ `start-online.ps1` สำหรับ tunnel เพียงตัวเดียว

## Git credentials

สคริปต์ไม่เก็บ token หรือ secret ใด ๆ หาก `git push` ไม่ผ่าน ให้ตั้งค่าบนเครื่อง 105 โดยไม่ใส่ token ลงไฟล์ repo เช่นใช้ GitHub CLI:

```powershell
gh auth login
git config --global user.name "ชื่อของคุณ"
git config --global user.email "อีเมลของคุณ"
git push origin main
```

บัญชีที่ login ต้องมีสิทธิ์เขียน `gmhomyai/Custom-World` หากใช้ HTTPS และไม่ใช้ `gh` ให้ใช้ Git Credential Manager หรือ SSH key แทนการฝัง token ใน URL/สคริปต์
