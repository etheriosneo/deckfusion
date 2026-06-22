const WebSocket = require('ws');
const http = require('http');
const crypto = require('crypto');
const { spawn } = require('child_process');
const { Bonjour } = require('bonjour-service');
const qrcode = require('qrcode-terminal');
const os = require('os');

// Constants
const PORT = 8086;
const SERVICE_TYPE = 'deckfusion';
const DEFAULT_TOKEN = 'DeckFusionSecretKey123!';

// Helper to get local IP address
function getLocalIp() {
  const interfaces = os.networkInterfaces();
  const candidates = [];

  for (const name of Object.keys(interfaces)) {
    for (const iface of interfaces[name]) {
      if (iface.family === 'IPv4' && !iface.internal) {
        // Ignore APIPA addresses (169.254.x.x)
        if (iface.address.startsWith('169.254')) continue;
        candidates.push(iface.address);
      }
    }
  }

  // Prefer 192.168.x.x or 10.x.x.x addresses if multiple exist
  const preferred = candidates.find(ip => ip.startsWith('192.168') || ip.startsWith('10.'));
  return preferred || candidates[0] || '127.0.0.1';
}

// Setup Shared Encryption Token
const SECRET_TOKEN = process.env.DECKFUSION_TOKEN || DEFAULT_TOKEN;
console.log(`[Security] Using encryption token: "${SECRET_TOKEN}"`);

// Display Pairing QR Code
const localIp = getLocalIp();
const qrContent = `deckfusion:${localIp}:${PORT}:${SECRET_TOKEN}`;
console.log('\n--- DeckFusion Pairing QR Code ---');
console.log(`IP: ${localIp} | Port: ${PORT}`);
qrcode.generate(qrContent, { small: true });
console.log('----------------------------------\n');

// 1. Spawning Persistent PowerShell Process for ultra-fast, low-latency Windows Automation
console.log('[System] Launching persistent PowerShell worker...');
const psWorker = spawn('powershell.exe', ['-NoExit', '-Command', '-']);

psWorker.stdout.on('data', (data) => {
  // Debug output from PowerShell if needed
  const msg = data.toString().trim();
  if (msg) console.log(`[PowerShell Out] ${msg}`);
});

psWorker.stderr.on('data', (data) => {
  console.error(`[PowerShell Err] ${data.toString().trim()}`);
});

// Run command on persistent PowerShell process
function runPowerShell(cmd) {
  psWorker.stdin.write(cmd + '\n');
}

// Initialize Windows Forms assembly and custom C# core audio wrapper for session volume control
const startupScript = `
[void][System.Reflection.Assembly]::LoadWithPartialName('System.Windows.Forms')
[void][System.Reflection.Assembly]::LoadWithPartialName('System.Drawing')

# Load C# WASAPI bindings for per-session Volume control
$CSharpCode = @"
using System;
using System.Runtime.InteropServices;
using System.Collections.Generic;

namespace DeckFusionAudio {
    [Guid("5CDF2C82-841E-4546-9722-0CF74078229A"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioEndpointVolume {
        int RegisterControlChangeNotify(IntPtr client);
        int UnregisterControlChangeNotify(IntPtr client);
        int GetChannelCount(out uint channelCount);
        int SetMasterVolumeLevel(float levelDB, ref Guid eventContext);
        int SetMasterVolumeLevelScalar(float level, ref Guid eventContext);
        int GetMasterVolumeLevel(out float levelDB);
        int GetMasterVolumeLevelScalar(out float level);
        int SetMute([MarshalAs(UnmanagedType.Bool)] bool mute, ref Guid eventContext);
        int GetMute(out bool mute);
    }

    [Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDevice {
        int Activate(ref Guid id, int clsCtx, IntPtr activationParams, [MarshalAs(UnmanagedType.IUnknown)] out object interfacePointer);
    }

    [Guid("7991E19E-5901-4770-81FE-E5383D1DA7C4"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceCollection {
        int GetCount(out int count);
        int Item(int index, out IMMDevice device);
    }

    [Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceEnumerator {
        int EnumAudioEndpoints(int dataFlow, int stateMask, out IMMDeviceCollection devices);
        int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice device);
    }

    [Guid("77AA9950-17A6-4448-B125-E047871185D5"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionManager2 {
        int GetSessionEnumerator(out IAudioSessionEnumerator sessionList);
    }

    [Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionEnumerator {
        int GetCount(out int count);
        int GetSession(int sessionCount, out IAudioSessionControl session);
    }

    [Guid("F4B1A599-7266-4319-A8CA-E70ACB11E8CD"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionControl {
        int GetState(out int state);
        int GetDisplayName([MarshalAs(UnmanagedType.LPWStr)] out string displayName);
        // We need IAudioSessionControl2 for Process ID
    }

    [Guid("BFB7AA88-7233-4859-A8D5-9857B461D4C6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionControl2 {
        int GetState(out int state);
        int GetDisplayName([MarshalAs(UnmanagedType.LPWStr)] out string displayName);
        int GetIconPath([MarshalAs(UnmanagedType.LPWStr)] out string iconPath);
        int GetGroupingParam(out Guid groupingId);
        int SetGroupingParam(ref Guid groupingId, ref Guid eventContext);
        int GetSessionIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string sessionId);
        int GetSessionInstanceIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string sessionInstanceId);
        int GetProcessId(out uint processId);
        int IsSystemSoundsSession();
    }

    [Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface ISimpleAudioVolume {
        int SetMasterVolume(float level, ref Guid eventContext);
        int GetMasterVolume(out float level);
        int SetMute([MarshalAs(UnmanagedType.Bool)] bool mute, ref Guid eventContext);
        int GetMute(out bool mute);
    }

    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")]
    class MMDeviceEnumeratorComObject { }

    public class SessionVolumeController {
        private static IMMDeviceEnumerator GetEnumerator() {
            return (IMMDeviceEnumerator)new MMDeviceEnumeratorComObject();
        }

        public static float GetMasterVolume() {
            IMMDeviceEnumerator enumerator = GetEnumerator();
            IMMDevice device;
            enumerator.GetDefaultAudioEndpoint(0, 1, out device);
            Guid iid = typeof(IAudioEndpointVolume).GUID;
            object o;
            device.Activate(ref iid, 1, IntPtr.Zero, out o);
            IAudioEndpointVolume vol = (IAudioEndpointVolume)o;
            float val;
            vol.GetMasterVolumeLevelScalar(out val);
            Marshal.ReleaseComObject(vol);
            Marshal.ReleaseComObject(device);
            Marshal.ReleaseComObject(enumerator);
            return val;
        }

        public static void SetMasterVolume(float level) {
            IMMDeviceEnumerator enumerator = GetEnumerator();
            IMMDevice device;
            enumerator.GetDefaultAudioEndpoint(0, 1, out device);
            Guid iid = typeof(IAudioEndpointVolume).GUID;
            object o;
            device.Activate(ref iid, 1, IntPtr.Zero, out o);
            IAudioEndpointVolume vol = (IAudioEndpointVolume)o;
            Guid g = Guid.Empty;
            vol.SetMasterVolumeLevelScalar(level, ref g);
            Marshal.ReleaseComObject(vol);
            Marshal.ReleaseComObject(device);
            Marshal.ReleaseComObject(enumerator);
        }

        public static string ListSessions() {
            List<string> results = new List<string>();
            IMMDeviceEnumerator enumerator = GetEnumerator();
            IMMDevice device;
            enumerator.GetDefaultAudioEndpoint(0, 1, out device);
            Guid iid = typeof(IAudioSessionManager2).GUID;
            object o;
            device.Activate(ref iid, 1, IntPtr.Zero, out o);
            IAudioSessionManager2 manager = (IAudioSessionManager2)o;
            IAudioSessionEnumerator sessionEnum;
            manager.GetSessionEnumerator(out sessionEnum);
            int count;
            sessionEnum.GetCount(out count);
            for (int i = 0; i < count; i++) {
                IAudioSessionControl ctrl;
                sessionEnum.GetSession(i, out ctrl);
                IAudioSessionControl2 ctrl2 = ctrl as IAudioSessionControl2;
                if (ctrl2 != null) {
                    uint pid;
                    ctrl2.GetProcessId(out pid);
                    string name = "System Sounds";
                    if (ctrl2.IsSystemSoundsSession() != 0) {
                        name = "System Sounds";
                    } else if (pid > 0) {
                        try {
                            name = System.Diagnostics.Process.GetProcessById((int)pid).ProcessName;
                        } catch {
                            name = "Process_" + pid;
                        }
                    }
                    ISimpleAudioVolume vol = ctrl as ISimpleAudioVolume;
                    if (vol != null) {
                        float level;
                        vol.GetMasterVolume(out level);
                        bool mute;
                        vol.GetMute(out mute);
                        results.Add(name + ":" + level + ":" + mute);
                    }
                }
                Marshal.ReleaseComObject(ctrl);
            }
            Marshal.ReleaseComObject(sessionEnum);
            Marshal.ReleaseComObject(manager);
            Marshal.ReleaseComObject(device);
            Marshal.ReleaseComObject(enumerator);
            return string.Join("|", results.ToArray());
        }

        public static void SetSessionVolume(string name, float level) {
            IMMDeviceEnumerator enumerator = GetEnumerator();
            IMMDevice device;
            enumerator.GetDefaultAudioEndpoint(0, 1, out device);
            Guid iid = typeof(IAudioSessionManager2).GUID;
            object o;
            device.Activate(ref iid, 1, IntPtr.Zero, out o);
            IAudioSessionManager2 manager = (IAudioSessionManager2)o;
            IAudioSessionEnumerator sessionEnum;
            manager.GetSessionEnumerator(out sessionEnum);
            int count;
            sessionEnum.GetCount(out count);
            for (int i = 0; i < count; i++) {
                IAudioSessionControl ctrl;
                sessionEnum.GetSession(i, out ctrl);
                IAudioSessionControl2 ctrl2 = ctrl as IAudioSessionControl2;
                if (ctrl2 != null) {
                    uint pid;
                    ctrl2.GetProcessId(out pid);
                    string sname = "System Sounds";
                    if (ctrl2.IsSystemSoundsSession() != 0) {
                        sname = "System Sounds";
                    } else if (pid > 0) {
                        try {
                            sname = System.Diagnostics.Process.GetProcessById((int)pid).ProcessName;
                        } catch {
                            sname = "Process_" + pid;
                        }
                    }
                    if (sname.Equals(name, StringComparison.OrdinalIgnoreCase)) {
                        ISimpleAudioVolume vol = ctrl as ISimpleAudioVolume;
                        if (vol != null) {
                            Guid g = Guid.Empty;
                            vol.SetMasterVolume(level, ref g);
                        }
                    }
                }
                Marshal.ReleaseComObject(ctrl);
            }
            Marshal.ReleaseComObject(sessionEnum);
            Marshal.ReleaseComObject(manager);
            Marshal.ReleaseComObject(device);
            Marshal.ReleaseComObject(enumerator);
        }
    }
}
"@
Add-Type -TypeDefinition $CSharpCode -ErrorAction SilentlyContinue

# Win32 mouse emulation import
$MouseSignature = @"
[DllImport("user32.dll")]
public static extern void mouse_event(int dwFlags, int dx, int dy, int cButtons, int dwExtraInfo);
"@
Add-Type -MemberDefinition $MouseSignature -Name "Win32Mouse" -Namespace "Win32" -ErrorAction SilentlyContinue
`;

runPowerShell(startupScript);

// AES-GCM decryption/encryption helpers
function decryptPayload(base64Payload, secretToken) {
  try {
    const key = crypto.createHash('sha256').update(secretToken).digest().slice(0, 16); // 128-bit key
    const data = Buffer.from(base64Payload, 'base64');

    const iv = data.slice(0, 12);
    const authTag = data.slice(data.length - 16);
    const encrypted = data.slice(12, data.length - 16);

    const decipher = crypto.createDecipheriv('aes-128-gcm', key, iv);
    decipher.setAuthTag(authTag);
    let decrypted = decipher.update(encrypted, 'binary', 'utf8');
    decrypted += decipher.final('utf8');
    return JSON.parse(decrypted);
  } catch (err) {
    console.error('[Crypto] Decryption failed:', err.message);
    return null;
  }
}

function encryptPayload(jsonObj, secretToken) {
  try {
    const key = crypto.createHash('sha256').update(secretToken).digest().slice(0, 16); // 128-bit key
    const iv = crypto.randomBytes(12);
    const cipher = crypto.createCipheriv('aes-128-gcm', key, iv);

    let encrypted = cipher.update(JSON.stringify(jsonObj), 'utf8', 'binary');
    encrypted += cipher.final('binary');
    const authTag = cipher.getAuthTag();

    const result = Buffer.concat([
      iv,
      Buffer.from(encrypted, 'binary'),
      authTag
    ]);
    return result.toString('base64');
  } catch (err) {
    console.error('[Crypto] Encryption failed:', err.message);
    return '';
  }
}

// Windows Automation Function Handlers
const handleAction = (message) => {
  const { type, action, key, dx, dy, clickType, session, volume, level, mode, appPath } = message;

  switch (type) {
    case 'KEY_PRESS':
      // Send keyboard character or keys: "{ENTER}", "^c" (Ctrl+C), etc.
      console.log(`[Automation] Pressing key: ${key}`);
      runPowerShell(`[System.Windows.Forms.SendKeys]::SendWait("${key}")`);
      break;

    case 'MOUSE_MOVE':
      // Absolute positioning or relative movement
      if (dx !== undefined && dy !== undefined) {
        // Relative mouse delta simulation
        runPowerShell(`
          $pos = [System.Windows.Forms.Cursor]::Position
          [System.Windows.Forms.Cursor]::Position = New-Object System.Drawing.Point(($pos.X + ${Math.round(dx)}), ($pos.Y + ${Math.round(dy)}))
        `);
      }
      break;

    case 'MOUSE_CLICK':
      // Left (0x02 down, 0x04 up) or Right (0x08 down, 0x10 up) click
      console.log(`[Automation] Click mouse: ${clickType}`);
      if (clickType === 'RIGHT') {
        runPowerShell(`[Win32.Win32Mouse]::mouse_event(0x0008, 0, 0, 0, 0); [Win32.Win32Mouse]::mouse_event(0x0010, 0, 0, 0, 0)`);
      } else {
        runPowerShell(`[Win32.Win32Mouse]::mouse_event(0x0002, 0, 0, 0, 0); [Win32.Win32Mouse]::mouse_event(0x0004, 0, 0, 0, 0)`);
      }
      break;

    case 'SET_VOLUME':
      if (session === 'MASTER') {
        console.log(`[System] Setting master volume to: ${volume}`);
        runPowerShell(`[DeckFusionAudio.SessionVolumeController]::SetMasterVolume([float]${volume})`);
      } else if (session) {
        console.log(`[System] Setting app "${session}" volume to: ${volume}`);
        runPowerShell(`[DeckFusionAudio.SessionVolumeController]::SetSessionVolume("${session}", [float]${volume})`);
      }
      break;

    case 'SET_BRIGHTNESS':
      console.log(`[System] Setting brightness to: ${level}%`);
      runPowerShell(`
        try {
            Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightnessMethods | Invoke-CimMethod -MethodName WmiSetBrightness -Arguments @{ Timeout = 0; Brightness = ${level} }
        } catch {
            Write-Host "Brightness adjustments only supported on display monitors with backlight controls (Laptops)."
        }
      `);
      break;

    case 'PROJECT_DISPLAY':
      console.log(`[System] Switching project display mode: ${mode}`);
      // Options: DUPLICATE, EXTEND, INTERNAL (PC screen), EXTERNAL (Second screen)
      let switchArg = '/extend';
      if (mode === 'DUPLICATE') switchArg = '/clone';
      if (mode === 'INTERNAL') switchArg = '/internal';
      if (mode === 'EXTERNAL') switchArg = '/external';
      runPowerShell(`Start-Process "DisplaySwitch.exe" "${switchArg}"`);
      break;

    case 'LAUNCH_APP':
      console.log(`[System] Opening path / URL: ${appPath}`);
      // Use cmd /c start for maximum compatibility with both apps in PATH and full paths
      runPowerShell(`cmd /c start "" "${appPath}"`);
      break;

    case 'POWER_COMMAND':
      console.log(`[System] Executing power state command: ${action}`);
      if (action === 'SHUTDOWN') runPowerShell('shutdown /s /t 10');
      if (action === 'RESTART') runPowerShell('shutdown /r /t 10');
      if (action === 'SLEEP') runPowerShell('rundll32.exe powrprof.dll,SetSuspendState 0,1,0');
      break;

    default:
      console.warn(`[Automation] Unknown packet action type: ${type}`);
  }
};

// 2. Telemetry Collector (resilient Windows performance querying)
async function getTelemetryData() {
  return new Promise((resolve) => {
    // Queries System CPU usage, Memory Usage, and fetches temperatures from LibreHardwareMonitor if running, or falls back to WMI/Nvidia-Smi.
    // Wrap entire command in a string to pass to persistent shell
    const script = `
      try {
        $cpu = (Get-CimInstance Win32_Processor | Measure-Object -Property LoadPercentage -Average).Average
        $os = Get-CimInstance Win32_OperatingSystem
        $freeMem = $os.FreePhysicalMemory
        $totalMem = $os.TotalVisibleMemorySize
        $ram = [Math]::Round((($totalMem - $freeMem) / $totalMem) * 100)
        
        # CPU Temperature (WMI fallback)
        $cpuTemp = 0
        $thermal = Get-CimInstance -Namespace root/wmi -ClassName MSAcpi_ThermalZoneTemperature -ErrorAction SilentlyContinue
        if ($thermal) {
          $cpuTemp = ($thermal.CurrentTemperature / 10) - 273.15
        }

        # GPU Temperature (Nvidia fallback)
        $gpuTemp = 0
        if (Get-Command nvidia-smi -ErrorAction SilentlyContinue) {
          $nvidia = nvidia-smi --query-gpu=temperature.gpu --format=csv,noheader -ErrorAction SilentlyContinue
          if ($nvidia) { $gpuTemp = [int]$nvidia }
        }

        echo "TELEMETRY_OUT:$cpu|$ram|$cpuTemp|$gpuTemp"
      } catch {
        echo "TELEMETRY_OUT:0|0|0|0"
      }
    `;

    // We execute this query and fetch audio sessions asynchronously
    const tempListener = (data) => {
      const line = data.toString().trim();
      const match = line.split('\n').find(l => l.startsWith('TELEMETRY_OUT:'));
      if (match) {
        psWorker.stdout.off('data', tempListener);
        const [cpu, ram, cpuTemp, gpuTemp] = match.substring(14).split('|').map(parseFloat);
        resolve({ cpu: cpu || 0, ram: ram || 0, cpuTemp: cpuTemp || 0, gpuTemp: gpuTemp || 0 });
      }
    };

    psWorker.stdout.on('data', tempListener);
    runPowerShell(script);
  });
}

function getAudioSessions() {
  return new Promise((resolve) => {
    const script = `
      try {
        $master = [DeckFusionAudio.SessionVolumeController]::GetMasterVolume()
        $sessions = [DeckFusionAudio.SessionVolumeController]::ListSessions()
        echo "AUDIO_OUT:$master|$sessions"
      } catch {
        echo "AUDIO_OUT:0|"
      }
    `;

    const audioListener = (data) => {
      const line = data.toString().trim();
      const match = line.split('\n').find(l => l.startsWith('AUDIO_OUT:'));
      if (match) {
        psWorker.stdout.off('data', audioListener);
        const raw = match.substring(10);
        const parts = raw.split('|');
        const masterVol = parseFloat(parts[0]) || 0;

        const sessions = [];
        // Add master volume as a special session
        sessions.push({ name: 'MASTER', volume: masterVol, muted: false });

        for (let i = 1; i < parts.length; i++) {
          if (!parts[i]) continue;
          const [name, vol, mute] = parts[i].split(':');
          if (name) {
            sessions.push({
              name: name,
              volume: parseFloat(vol) || 0,
              muted: mute === 'True'
            });
          }
        }
        resolve(sessions);
      }
    };

    psWorker.stdout.on('data', audioListener);
    runPowerShell(script);
  });
}

// Create HTTP Server
const server = http.createServer((req, res) => {
  res.writeHead(200, { 'Content-Type': 'text/plain' });
  res.end('DeckFusion Desktop Agent running.\n');
});

// Create WebSocket Server
const wss = new WebSocket.Server({ server });

wss.on('connection', (ws) => {
  console.log('[WebSocket] Client connected.');

  // Send initial data immediately
  sendTelemetryAndAudio(ws);

  // Set up periodic push (every 2 seconds)
  const pushInterval = setInterval(() => {
    if (ws.readyState === WebSocket.OPEN) {
      sendTelemetryAndAudio(ws);
    } else {
      clearInterval(pushInterval);
    }
  }, 2000);

  ws.on('message', (message) => {
    try {
      const encryptedData = message.toString();
      // Decrypt AES-GCM packet
      const decrypted = decryptPayload(encryptedData, SECRET_TOKEN);

      if (decrypted) {
        console.log('[WebSocket] Decrypted Action:', JSON.stringify(decrypted));
        handleAction(decrypted);
      } else {
        console.warn('[WebSocket] Warning: Received message that failed decryption. Verify Secret Keys.');
      }
    } catch (e) {
      console.error('[WebSocket] Error handling frame payload:', e.message);
    }
  });

  ws.on('close', () => {
    console.log('[WebSocket] Client disconnected.');
    clearInterval(pushInterval);
  });
});

async function sendTelemetryAndAudio(ws) {
  try {
    const telemetry = await getTelemetryData();
    const sessions = await getAudioSessions();

    const payload = {
      type: 'STATE_PUSH',
      telemetry: telemetry,
      audioSessions: sessions
    };

    const encrypted = encryptPayload(payload, SECRET_TOKEN);
    if (encrypted && ws.readyState === WebSocket.OPEN) {
      ws.send(encrypted);
    }
  } catch (err) {
    console.error('[Telemetry] Error pulling telemetry update:', err.message);
  }
}

// Start Server
server.listen(PORT, () => {
  console.log(`[Server] Listening on http://localhost:${PORT}`);

  // 3. Register mDNS Bonjour Service for Zero-Config Client Pairing
  const bonjour = new Bonjour();
  const ad = bonjour.publish({
    name: 'DeckFusion Desktop Host',
    type: SERVICE_TYPE,
    port: PORT,
    protocol: 'tcp',
    txt: { version: '1.0.0', secure: 'true' }
  });

  ad.on('up', () => {
    console.log(`[mDNS] Advertising local service '_${SERVICE_TYPE}._tcp' on port ${PORT}`);
  });

  ad.on('error', (err) => {
    console.error('[mDNS] Bonjour registration failed:', err.message);
  });
});
