param(
    [Parameter(Mandatory=$true)][Guid]$MangaId,
    [Parameter(Mandatory=$true)][Guid]$ChapterId,
    [string]$BaseUrl = 'http://localhost:8080'
)

$ErrorActionPreference = 'Stop'
# Uses only a dedicated account created by this run. Never prints passwords or JWTs.
$suffix = [Guid]::NewGuid().ToString('N').Substring(0, 12)
$username = 'history_test_' + $suffix
$password = [Guid]::NewGuid().ToString('N') + '!a9'
$base = $BaseUrl.TrimEnd('/')

function Request-Json($method, $path, $body, $headers = @{}) {
    $params = @{ Method=$method; Uri=($base+$path); Headers=$headers }
    if ($null -ne $body) {
        $params.ContentType = 'application/json'
        $params.Body = ($body | ConvertTo-Json -Compress)
    }
    Invoke-RestMethod @params
}

try {
    # Fail before creating an account if the chapter is unavailable or demo data.
    $chapter = Request-Json 'GET' "/api/v1/chapters/$ChapterId/pages" $null
    if ([Guid]$chapter.mangaId -ne $MangaId -or $chapter.totalPages -lt 1 -or
        $ChapterId -eq [Guid]'33333333-3333-4333-8333-333333333333') {
        throw 'A real, readable chapter belonging to MangaId is required.'
    }
    $null = Request-Json 'POST' '/api/auth/register' @{
        username=$username; email=($username+'@example.com'); password=$password
    }
    $account = Request-Json 'POST' '/api/auth/login' @{ usernameOrEmail=$username; password=$password }
    if (!$account.token -or !$account.id) { throw 'Login did not return a token and user ID.' }
    $headers = @{ Authorization=('Bearer '+$account.token) }
    $me = Request-Json 'GET' '/api/auth/me' $null $headers
    if ($me.id -ne $account.id) { throw 'Token resolved to a different account.' }
    $progressPath = "/api/v1/me/reading-progress/$MangaId"
    $saved = Request-Json 'PUT' $progressPath @{chapterId=$ChapterId.ToString(); lastPage=1} $headers
    if ($saved.lastPage -ne 1 -or [Guid]$saved.chapterId -ne $ChapterId) { throw 'Initial save failed.' }
    $page = [Math]::Min(2, [int]$chapter.totalPages)
    $null = Request-Json 'PUT' $progressPath @{chapterId=$ChapterId.ToString(); lastPage=$page} $headers
    # Log in again to prove the data belongs to the account, not a browser session.
    $account = Request-Json 'POST' '/api/auth/login' @{usernameOrEmail=$username; password=$password}
    $headers.Authorization = 'Bearer '+$account.token
    $restored = Request-Json 'GET' $progressPath $null $headers
    if ($restored.lastPage -ne $page -or [Guid]$restored.chapterId -ne $ChapterId) { throw 'Progress did not persist after login.' }
    $history = Request-Json 'GET' '/api/v1/me/reading-history?page=0&size=20' $null $headers
    $match = @($history.items | Where-Object { [Guid]$_.mangaId -eq $MangaId })
    if ($match.Count -ne 1 -or $match[0].lastPage -ne $page) { throw 'History missing or duplicated.' }
    Write-Host "PASS: registered and logged in; saved/updated/restored progress; history contains one entry. Test account: $username"
} catch {
    # Do not dump response bodies or request headers that may contain credentials.
    Write-Host "FAIL: reading-history smoke test did not finish. Check backend/database connectivity and logs. Test account (if created): $username"
    exit 1
} finally {
    $password = $null
    $headers = $null
    $account = $null
}
