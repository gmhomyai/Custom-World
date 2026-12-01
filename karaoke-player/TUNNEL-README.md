# HOMYAI Stable Domain (Cloudflare Named Tunnel)

โดเมนถาวรของเครื่องเซิร์ฟเวอร์ 105 คือ **`homyai.party`** (จดทะเบียนผ่าน Cloudflare Registrar) ใช้ Cloudflare Named Tunnel ตัวเดียวร่วมกันทั้ง Palworld Panel และ Karaoke

## ลิงก์ที่ใช้งาน

| ลิงก์ | ปลายทาง |
|---|---|
| <https://homyai.party/> | Palworld Panel (Apache/XAMPP พอร์ต 80) |
| <https://www.homyai.party/> | Palworld Panel |
| <https://panel.homyai.party/> | Palworld Panel |
| <https://pal.homyai.party/> | Palworld Panel |
| <https://karaoke.homyai.party/karaoke-player/> | Karaoke (Node พอร์ต 8787) |

ลิงก์ config สำหรับ APK:

```text
https://raw.githubusercontent.com/gmhomyai/Custom-World/main/karaoke-player/server-config.json
```

## โครงสร้าง tunnel

- Tunnel name: `homyai-karaoke`
- Tunnel ID: `a3829447-c24d-4f86-b0d8-cecb62aee927`
- Config: `C:\Users\homyai-home\.cloudflared\config-homyai.yml`
- Credentials: `C:\Users\homyai-home\.cloudflared\a3829447-c24d-4f86-b0d8-cecb62aee927.json`

> tunnel นี้อยู่ใน Cloudflare account **Homyai001** ซึ่งเป็น account เดียวกับโดเมน `homyai.party` (สำคัญ: tunnel กับโดเมนต้องอยู่ account เดียวกัน)

## Scheduled Task

Task ชื่อ **`HomYai HomyaiParty Tunnel`** รันด้วยสิทธิ์ SYSTEM ตอนเปิดเครื่อง:

```powershell
# ต้องใช้ Administrator
Get-ScheduledTask -TaskName 'HomYai HomyaiParty Tunnel'
Start-ScheduledTask -TaskName 'HomYai HomyaiParty Tunnel'
```

สคริปต์ติดตั้ง/ซ่อม task อยู่ที่ `install-homyai-tunnel.ps1` (ในโฟลเดอร์นี้)

## สิ่งที่ต้องรู้

- **Palworld ตัวเกม** ยังใช้ playit.gg เหมือนเดิม เพราะ Cloudflare Tunnel ไม่รองรับ UDP
- **PalPanel Discord** อัปเดตเป็นลิงก์ถาวร `https://homyai.party/` แล้ว และปิด task quick tunnel เดิม (`PalPanel Cloudflare Tunnel`) เพื่อไม่ให้มี URL สุ่มซ้ำ
- **`qd.je`** ถูกพักไว้ เพราะ nameserver ยังอยู่ที่ DigitalPlat; หากต้องการใช้ภายหลังต้องเปลี่ยน NS เป็น `khloe.ns.cloudflare.com` และ `razvan.ns.cloudflare.com` ก่อน

## อัปเดตลิงก์ APK

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\karaoke-player\update-tunnel-config.ps1 `
  -RepoRoot . -TunnelUrl https://karaoke.homyai.party -DryRun
```

เมื่อไม่ใส่ `-DryRun` สคริปต์จะเขียน `onlineUrl` เป็น `https://karaoke.homyai.party/karaoke-player/` แล้ว commit/push เฉพาะ `server-config.json`

## Git credentials

สคริปต์ไม่เก็บ token หรือ secret ใด ๆ หาก `git push` ไม่ผ่าน ให้ตั้งค่าบนเครื่อง 105 โดยไม่ใส่ token ลงไฟล์ repo เช่นใช้ GitHub CLI:

```powershell
gh auth login
git config --global user.name "ชื่อของคุณ"
git config --global user.email "อีเมลของคุณ"
git push origin main
```
