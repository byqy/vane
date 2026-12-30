<#
.SYNOPSIS
    Idempotent demo-data initializer (ADM-14, M4).

.DESCRIPTION
    Creates a demo notice, a demo article and a portal member account through the
    existing admin API. Re-running the script is safe: existing items are reported
    as "exists" and skipped. With -Check no demo entities are created; the script
    only signs in and performs read-only lookups.

    Credentials are never stored in this repository. Pass -Username/-Password,
    or -CredentialsFile pointing to a JSON file with username/password (the same
    shape as the agent credentials file in the user profile).

    The content payload lives in demo-data.json next to this script and is read
    with explicit UTF-8 encoding, so the script itself stays ASCII-only and works
    on Windows PowerShell 5.1 as well as PowerShell 7.

    LOCAL / THROWAWAY ENVIRONMENTS ONLY: demo-data.json contains a fixed demo
    password. Never run this script against a production deployment.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\init-demo-data.ps1 -Check `
      -CredentialsFile <path-to-credentials.json>

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\init-demo-data.ps1 `
      -BaseUrl http://127.0.0.1:8080 -Username admin -Password 'Admin@12345' -Json
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = 'http://127.0.0.1:8080',
    [string]$Username,
    [string]$Password,
    [string]$CredentialsFile,
    [string]$DataFile,
    [switch]$Check,
    [switch]$Json,
    [switch]$AllowRemote
)

$ErrorActionPreference = 'Stop'
$baseUri = [Uri]$BaseUrl
if (-not $AllowRemote -and $baseUri.Host -notin @('127.0.0.1', 'localhost', '::1')) {
    throw "Refusing to seed demo data against non-local host '$($baseUri.Host)'. Pass -AllowRemote to override."
}
# Local/dev calls must not go through an HTTP proxy.
$env:HTTP_PROXY = ''
$env:HTTPS_PROXY = ''
$env:NO_PROXY = '127.0.0.1,localhost'

if ([string]::IsNullOrWhiteSpace($DataFile)) {
    $DataFile = Join-Path $PSScriptRoot 'demo-data.json'
}
if (-not (Test-Path $DataFile)) {
    throw "Demo data file not found: $DataFile"
}
$data = Get-Content -Raw -Encoding UTF8 -Path $DataFile | ConvertFrom-Json

if ([string]::IsNullOrWhiteSpace($Username) -or [string]::IsNullOrWhiteSpace($Password)) {
    if ([string]::IsNullOrWhiteSpace($CredentialsFile)) {
        throw 'Provide -Username/-Password or -CredentialsFile (JSON with username/password).'
    }
    if (-not (Test-Path $CredentialsFile)) {
        throw "Credentials file not found: $CredentialsFile"
    }
    $cred = Get-Content -Raw -Encoding UTF8 -Path $CredentialsFile | ConvertFrom-Json
    $Username = $cred.username
    $Password = $cred.password
}
if ([string]::IsNullOrWhiteSpace($Username) -or [string]::IsNullOrWhiteSpace($Password)) {
    throw 'Credentials are incomplete (username/password required).'
}

$results = New-Object System.Collections.Generic.List[object]

function Write-Line([string]$Text) {
    if (-not $Json) { Write-Output $Text }
}

function Add-Result([string]$Name, [string]$State, [string]$Detail) {
    $results.Add([pscustomobject]@{ name = $Name; state = $State; detail = $Detail })
    Write-Line ('[{0}] {1} {2}' -f $State, $Name, $Detail)
}

function Api([string]$Method, [string]$Path, $Body, [string]$Token) {
    $headers = @{ 'Accept-Language' = 'zh-CN' }
    if ($Token) { $headers['Authorization'] = 'Bearer ' + $Token }
    $params = @{
        Method          = $Method
        Uri             = ($BaseUrl.TrimEnd('/') + $Path)
        Headers         = $headers
        ContentType     = 'application/json'
        UseBasicParsing = $true
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 10 -Compress
        # Windows PowerShell 5.1 sends string bodies as ANSI, which turns CJK text into '?'.
        # Sending explicit UTF-8 bytes keeps the demo translations intact on both PS 5.1 and 7.
        $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes($json)
    }
    return Invoke-RestMethod @params
}

function Fail-Detail($ErrorRecord) {
    $status = 0
    if ($ErrorRecord.Exception.Response) {
        $status = [int]$ErrorRecord.Exception.Response.StatusCode
    }
    return 'HTTP {0}: {1}' -f $status, $ErrorRecord.Exception.Message
}

# ---- login ----
try {
    $login = Api -Method Post -Path '/api/v1/auth/login' -Body @{ username = $Username; password = $Password }
    $token = $login.accessToken
    if (-not $token) { throw 'login response has no accessToken' }
} catch {
    Add-Result 'login' 'failed' (Fail-Detail $_)
    if ($Json) { $results | ConvertTo-Json -Depth 5 }
    exit 1
}
Add-Result 'login' 'ok' ('signed in as ' + $Username)

$page = '?page%5Bsize%5D=100'

# ---- demo notice ----
$noticeExists = $false
try {
    $notices = Api -Method Get -Path ('/api/v1/admin/notices' + $page) -Token $token
    foreach ($item in @($notices.items)) {
        foreach ($tr in @($item.translations)) {
            if ($tr.title -and $tr.title.Contains($data.notice.marker)) { $noticeExists = $true; break }
        }
        if ($noticeExists) { break }
    }
} catch {
    Add-Result 'notice.lookup' 'failed' (Fail-Detail $_)
}
if ($noticeExists) {
    Add-Result 'notice' 'exists' 'demo notice already present'
} elseif ($Check) {
    Add-Result 'notice' 'would-create' $data.notice.translations[0].title
} else {
    try {
        $body = @{ level = $data.notice.level; pinned = $data.notice.pinned; translations = $data.notice.translations }
        $created = Api -Method Post -Path '/api/v1/admin/notices' -Body $body -Token $token
        Add-Result 'notice' 'created' $data.notice.translations[0].title
        if ($created -and $created.id) {
            try {
                Api -Method Post -Path ('/api/v1/admin/notices/' + $created.id + '/publish') -Token $token | Out-Null
                Add-Result 'notice.publish' 'ok' 'published'
            } catch {
                Add-Result 'notice.publish' 'warning' (Fail-Detail $_)
            }
        }
    } catch {
        Add-Result 'notice' 'failed' (Fail-Detail $_)
    }
}

# ---- demo article ----
$articleExists = $false
try {
    $articles = Api -Method Get -Path ('/api/v1/admin/articles' + $page) -Token $token
    foreach ($item in @($articles.items)) {
        if ($item.slug -eq $data.article.slug) { $articleExists = $true; break }
    }
} catch {
    Add-Result 'article.lookup' 'failed' (Fail-Detail $_)
}
if ($articleExists) {
    Add-Result 'article' 'exists' $data.article.slug
} elseif ($Check) {
    Add-Result 'article' 'would-create' $data.article.slug
} else {
    try {
        $categories = Api -Method Get -Path '/api/v1/admin/categories' -Token $token
        $category = @($categories) | Select-Object -First 1
        if (-not $category) { throw 'no category available; seed V19 first' }
        $body = @{
            slug         = $data.article.slug
            categoryId   = $category.id
            translations = $data.article.translations
        }
        $created = Api -Method Post -Path '/api/v1/admin/articles' -Body $body -Token $token
        Add-Result 'article' 'created' $data.article.slug
        if ($created -and $created.id) {
            try {
                Api -Method Post -Path ('/api/v1/admin/articles/' + $created.id + '/publish') -Token $token | Out-Null
                Add-Result 'article.publish' 'ok' 'published'
            } catch {
                Add-Result 'article.publish' 'warning' (Fail-Detail $_)
            }
        }
    } catch {
        Add-Result 'article' 'failed' (Fail-Detail $_)
    }
}

# ---- demo portal member ----
$memberExists = $false
$canManageUsers = $true
try {
    $users = Api -Method Get -Path ('/api/v1/admin/users?username=' + [uri]::EscapeDataString($data.member.username)) -Token $token
    foreach ($item in @($users.items)) {
        if ($item.username -eq $data.member.username) { $memberExists = $true; break }
    }
} catch {
    $canManageUsers = $false
    Add-Result 'member.lookup' 'warning' 'no system:user permission; account step skipped'
}
if ($memberExists) {
    Add-Result 'member' 'exists' $data.member.username
} elseif (-not $canManageUsers) {
    Add-Result 'member' 'skipped' 'requires an admin account with system:user:create/update'
} elseif ($Check) {
    Add-Result 'member' 'would-create' $data.member.username
} else {
    try {
        function Find-Dept($nodes, $code) {
            foreach ($n in @($nodes)) {
                if ($n.code -eq $code) { return $n }
                if ($n.children) {
                    $hit = Find-Dept $n.children $code
                    if ($hit) { return $hit }
                }
            }
            return $null
        }
        $depts = Api -Method Get -Path '/api/v1/admin/depts/tree' -Token $token
        $dept = Find-Dept $depts $data.member.deptCode
        if (-not $dept) { throw ('department not found: ' + $data.member.deptCode) }
        $roles = Api -Method Get -Path ('/api/v1/admin/roles' + $page) -Token $token
        $role = @($roles.items) | Where-Object { $_.code -eq $data.member.roleCode } | Select-Object -First 1
        if (-not $dept) { throw 'no department available' }
        if (-not $role) { throw ('role not found: ' + $data.member.roleCode) }
        $body = @{
            username = $data.member.username
            password = $data.member.password
            nickname = $data.member.nickname
            deptId   = $dept.id
        }
        $created = Api -Method Post -Path '/api/v1/admin/users' -Body $body -Token $token
        if (-not $created -or -not $created.id) { throw 'user creation returned no id' }
        Api -Method Put -Path ('/api/v1/admin/users/' + $created.id + '/roles') -Body @{ roleIds = @($role.id) } -Token $token | Out-Null
        Add-Result 'member' 'created' ($data.member.username + ' / [redacted] / role ' + $data.member.roleCode)
    } catch {
        Add-Result 'member' 'failed' (Fail-Detail $_)
    }
}

Write-Line '---'
Write-Line ('Summary: {0} created, {1} existing, {2} failed' -f `
    @($results | Where-Object { $_.state -eq 'created' }).Count, `
    @($results | Where-Object { $_.state -eq 'exists' }).Count, `
    @($results | Where-Object { $_.state -eq 'failed' }).Count)

if ($Json) { $results | ConvertTo-Json -Depth 5 }
if (@($results | Where-Object { $_.state -eq 'failed' }).Count -gt 0) { exit 1 }
exit 0
