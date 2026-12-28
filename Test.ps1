#Requires -Version 5.1
param([Parameter(Mandatory)][string]$Tools,[string]$OutDir=(Join-Path $PSScriptRoot 'build'))
$ErrorActionPreference='Stop'
$jdk=Join-Path $Tools 'jdk\bin'
$out=Join-Path $OutDir ('tests-'+[guid]::NewGuid().ToString('N'))
$null=[IO.Directory]::CreateDirectory($out)
$src=Join-Path $PSScriptRoot 'app\src\main\java\io\github\lyh11123\quietskip'
& "$jdk\javac.exe" --release 8 -encoding UTF-8 -proc:none -d $out "$src\Policy.java" "$PSScriptRoot\test\PolicyTest.java" "$src\FeedSession.java" "$PSScriptRoot\test\FeedSessionTest.java"
if($LASTEXITCODE){throw 'Test compilation failed'}
& "$jdk\java.exe" -cp $out io.github.lyh11123.quietskip.PolicyTest
if($LASTEXITCODE){throw 'Policy checks failed'}
& "$jdk\java.exe" -cp $out io.github.lyh11123.quietskip.FeedSessionTest
if($LASTEXITCODE){throw 'Feed session checks failed'}
