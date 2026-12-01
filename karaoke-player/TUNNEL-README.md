# อัปเดตลิงก์ Karaoke Named Tunnel

สคริปต์นี้ใช้กับเครื่องเซิร์ฟเวอร์ 105 และใช้ **Named Tunnel เดิม** จาก `%USERPROFILE%\.cloudflared\config.yml` ไม่สร้าง Quick Tunnel ใหม่ จากนั้นอัปเดต `server-config.json` ให้ APK อ่านลิงก์จาก raw GitHub

## ใช้งาน

ต้องเปิดเว็บ Karaoke ที่ `http://127.0.0.1:8787` และมี `hostname` ใน config เดิมก่อน แล้วรันจาก root ของ repo:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\karaoke-player\start-online.ps1
```

หรือดับเบิลคลิก `karaoke-player\start-online.bat` สคริปต์จะอ่าน tunnel/hostname เดิม แล้วรัน `cloudflared tunnel run <tunnel-id>` จากนั้นทำสิ่งต่อไปนี้:

1. เขียน `onlineUrl` เป็น `https://<hostname เดิม>/karaoke-player/`
2. ตรวจ JSON ด้วย `ConvertFrom-Json` ก่อนเขียนไฟล์
3. `git add` เฉพาะ `server-config.json`
4. commit ด้วยข้อความ `Update online tunnel URL`
5. push ไป `origin main`

ทดสอบโดยไม่เขียนไฟล์หรือ push:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\karaoke-player\update-tunnel-config.ps1 `
  -RepoRoot . -TunnelUrl https://qd.je -DryRun
```

หากเว็บเซิร์ฟเวอร์อยู่ในโฟลเดอร์อื่นและต้องการให้สคริปต์ช่วยเปิด Node ด้วย ให้ใช้:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\karaoke-player\start-online.ps1 `
  -StartServer -ServerRoot 'C:\path\to\karaoke-player'
```

> ถ้า `server.mjs` ของเว็บมีการเริ่ม named tunnel เองอยู่แล้ว อย่าเปิด launcher นี้ซ้ำ เพราะจะทำให้ tunnel เดียวกันทำงานสอง process ให้เลือกใช้วิธีใดวิธีหนึ่ง

## ตั้ง tunnel ให้รันถาวร (ต้องใช้ Administrator)

```powershell
Start-Process powershell -Verb RunAs -ArgumentList @(
  '-NoProfile','-ExecutionPolicy','Bypass','-File',
  'C:\Custom-World\karaoke-player\install-tunnel-task.ps1'
)
```

สคริปต์จะหยุดเฉพาะ cloudflared ที่เป็นของ Karaoke (`tunnel ID` เดิม หรือ `cloudflared-quick.yml`) ไม่แตะ playit/Palworld แล้วสร้าง Scheduled Task ชื่อ `HomYai Karaoke Tunnel` ให้เริ่มตอนเปิดเครื่อง

## ต้องเปลี่ยน Nameserver ที่ DigitalPlat

โดเมน `qd.je` ต้องชี้ nameserver ไปที่ Cloudflare ก่อน ลิงก์จึงจะใช้งานได้:

```text
khloe.ns.cloudflare.com
razvan.ns.cloudflare.com
```

เปลี่ยนได้ที่ Dashboard ของ DigitalPlat: <https://domain.digitalplat.org/> จากนั้นรอ Cloudflare ตรวจสอบจนสถานะ zone เป็น Active

## Git credentials

สคริปต์ไม่เก็บ token หรือ secret ใด ๆ หาก `git push` ไม่ผ่าน ให้ตั้งค่าบนเครื่อง 105 โดยไม่ใส่ token ลงไฟล์ repo เช่นใช้ GitHub CLI:

```powershell
gh auth login
git config --global user.name "ชื่อของคุณ"
git config --global user.email "อีเมลของคุณ"
git push origin main
```

บัญชีที่ login ต้องมีสิทธิ์เขียน `gmhomyai/Custom-World` หากใช้ HTTPS และไม่ใช้ `gh` ให้ใช้ Git Credential Manager หรือ SSH key แทนการฝัง token ใน URL/สคริปต์
