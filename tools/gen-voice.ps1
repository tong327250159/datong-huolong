# 生成大同攉龙语音包：普通话 / 大同话 × 男声 / 女声
# 用法：pwsh scripts/gen-voice.ps1
# 依赖 Windows 自带 SAPI 语音（Microsoft Kangkang 男声、Microsoft Huihui 女声），合成到 scripts/_voice_tmp 后由 trim-voice.py 处理
Add-Type -AssemblyName System.Speech
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$lines = Get-Content (Join-Path $PSScriptRoot "voice-lines.json") -Raw -Encoding UTF8 | ConvertFrom-Json
$tmp = Join-Path $PSScriptRoot "_voice_tmp"
if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
New-Item -ItemType Directory -Path $tmp | Out-Null

# variant: c=普通话 d=大同话  m=男声 f=女声
$variants = @(
    @{ id = "cm"; voice = "Microsoft Kangkang"; rate = 1;  lang = "c" },
    @{ id = "cf"; voice = "Microsoft Huihui Desktop"; rate = 1;  lang = "c" },
    @{ id = "dm"; voice = "Microsoft Kangkang"; rate = -1; lang = "d" },
    @{ id = "df"; voice = "Microsoft Huihui Desktop"; rate = -1; lang = "d" }
)
$fmt = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000, [System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen, [System.Speech.AudioFormat.AudioChannel]::Mono)
$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer
$props = $lines.keys.PSObject.Properties
foreach ($v in $variants) {
    $dir = Join-Path $tmp $v.id
    New-Item -ItemType Directory -Path $dir | Out-Null
    $synth.SelectVoice($v.voice)
    $synth.Rate = $v.rate
    foreach ($p in $props) {
        $text = $p.Value.($v.lang)
        $out = Join-Path $dir ($p.Name + ".wav")
        $synth.SetOutputToWaveFile($out, $fmt)
        $synth.Speak($text)
        $synth.SetOutputToNull()
    }
    Write-Output ("variant " + $v.id + " done")
}
$synth.Dispose()
& "C:\Program Files\Freefall\brain\python\python.exe" -B (Join-Path $PSScriptRoot "trim-voice.py")
Remove-Item $tmp -Recurse -Force