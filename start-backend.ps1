if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath "$env:JAVA_HOME\bin\java.exe")) {
    $preferredJdk = "$env:USERPROFILE\.jdks\temurin-17.0.18"
    if (Test-Path -LiteralPath "$preferredJdk\bin\java.exe") {
        $env:JAVA_HOME = $preferredJdk
    } else {
        $candidateJdk = Get-ChildItem -Path "$env:USERPROFILE\.jdks", "C:\Program Files\Java", "C:\Program Files\Eclipse Adoptium" -Recurse -Filter java.exe -ErrorAction SilentlyContinue |
            Select-Object -First 1 -ExpandProperty DirectoryName
        if (-not $candidateJdk) {
            throw "JDK not found. Set JAVA_HOME or install JDK 17+."
        }
        $env:JAVA_HOME = Split-Path -Parent $candidateJdk
    }
}

$env:Path = "$env:JAVA_HOME\bin;$env:Path"

$maven = "C:\Users\24393\.m2\wrapper\dists\apache-maven-3.9.14-bin\1cb7fhup6b5n3bed6kckbrnspv\apache-maven-3.9.14\bin\mvn.cmd"
if (-not (Test-Path -LiteralPath $maven)) {
    $candidate = Get-ChildItem -Path "$env:USERPROFILE\.m2\wrapper\dists" -Recurse -Filter mvn.cmd -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $candidate) {
        throw "Maven not found. Install Maven or run from IDEA."
    }
    $maven = $candidate
}

Set-Location -LiteralPath "$PSScriptRoot\backend"
& $maven spring-boot:run
