package pl.aura;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Czyta i steruje aplikacją Spotify przez systemowe sterowanie multimediami Windows (bez logowania). */
final class Spotify {
    static volatile String title = "", artist = "";
    static volatile double position, duration;
    static volatile boolean playing;
    private static volatile long updated;
    private static Process process;
    static final boolean WINDOWS = System.getProperty("os.name").toLowerCase().startsWith("windows");

    private static final String SCRIPT = """
            param([string]$mode, [int]$parentId)
            [Console]::OutputEncoding = [Text.Encoding]::UTF8
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            $asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
            function Await($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $t.Wait(-1) | Out-Null; $t.Result }
            $null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
            $mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
            do {
              $s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1
              if ($mode -eq 'next' -and $s) { Await ($s.TrySkipNextAsync()) ([bool]) | Out-Null }
              elseif ($mode -eq 'prev' -and $s) { Await ($s.TrySkipPreviousAsync()) ([bool]) | Out-Null }
              elseif ($mode -eq 'toggle' -and $s) { Await ($s.TryTogglePlayPauseAsync()) ([bool]) | Out-Null }
              elseif ($mode -eq 'watch') {
                if ($s) {
                  $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
                  $t = $s.GetTimelineProperties()
                  $on = $s.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing'
                  $pos = $t.Position.TotalSeconds
                  if ($on) { $pos += ([DateTimeOffset]::Now - $t.LastUpdatedTime).TotalSeconds }
                  [Console]::WriteLine(($p.Title, $p.Artist, [int]$pos, [int]$t.EndTime.TotalSeconds, [int]$on) -join "`t")
                } else { [Console]::WriteLine("`t`t0`t0`t0") }
                if (-not (Get-Process -Id $parentId -ErrorAction SilentlyContinue)) { break }
                Start-Sleep -Milliseconds 1000
              }
            } while ($mode -eq 'watch')
            """;

    private static Path script() {
        return FabricLoader.getInstance().getConfigDir().resolve("mango-spotify.ps1");
    }

    private static Process start(String mode) throws IOException {
        Files.writeString(script(), SCRIPT);
        return new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
                script().toString(), mode, Long.toString(ProcessHandle.current().pid()))
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }

    static void init() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (process != null) process.destroy();
        }));
    }

    private static long lastStart;

    static void tick() {
        if (!WINDOWS) return;
        if (!Config.INSTANCE.spotify) {
            if (process != null) process.destroy();
            process = null;
            return;
        }
        if (process != null && process.isAlive() || System.currentTimeMillis() - lastStart < 10_000) return;
        lastStart = System.currentTimeMillis();
        try {
            process = start("watch");
            Process current = process;
            Thread reader = new Thread(() -> read(current), "mango-spotify");
            reader.setDaemon(true);
            reader.start();
        } catch (IOException e) {
            System.err.println("[Mango] Spotify: " + e);
        }
    }

    private static void read(Process p) {
        try (var in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] a = line.split("\t", -1);
                if (a.length != 5) continue;
                title = a[0];
                artist = a[1];
                position = Double.parseDouble(a[2]);
                duration = Double.parseDouble(a[3]);
                playing = a[4].equals("1");
                updated = System.currentTimeMillis();
            }
        } catch (Exception ignored) { }
    }

    static double now() {
        double p = position + (playing ? (System.currentTimeMillis() - updated) / 1000.0 : 0);
        return Math.max(0, Math.min(p, duration));
    }

    static void control(String mode) {
        if (!WINDOWS) return;
        try {
            start(mode);
        } catch (IOException e) {
            System.err.println("[Mango] Spotify: " + e);
        }
    }
}
