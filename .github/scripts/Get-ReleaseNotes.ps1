param(
    [Parameter(Mandatory)][AllowEmptyString()][string]$Changelog,
    [Parameter(Mandatory)][string]$Tag
)

$heading = [regex]'(?m)^ {0,3}##(?:[ \t][^\r\n]*)?(?:\r?\n|\z)'
$matchesForTag = @($heading.Matches($Changelog) | Where-Object {
    $_.Value.TrimEnd("`r", "`n") -ceq "## $Tag"
})
if ($matchesForTag.Count -ne 1) {
    throw "Expected exactly one release notes heading for $Tag."
}

$start = $matchesForTag[0].Index + $matchesForTag[0].Length
$next = $heading.Match($Changelog, $start)
$end = if ($next.Success) { $next.Index } else { $Changelog.Length }
$notes = $Changelog.Substring($start, $end - $start)
if ([string]::IsNullOrWhiteSpace($notes)) {
    throw "Release notes for $Tag are empty."
}
$notes
