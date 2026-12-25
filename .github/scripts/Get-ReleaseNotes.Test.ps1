$ErrorActionPreference = 'Stop'
$extract = Join-Path $PSScriptRoot 'Get-ReleaseNotes.ps1'
$tag = 'v0.3.1'

function Assert-Notes([string]$Changelog, [string]$Expected) {
    $actual = & $extract -Changelog $Changelog -Tag $tag
    if ($actual -cne $Expected) { throw 'Extracted release notes differ from expected content.' }
}

function Assert-Invalid([string]$Changelog, [string]$Expected) {
    try {
        $null = & $extract -Changelog $Changelog -Tag $tag
    } catch {
        if ($_.Exception.Message -cne $Expected) { throw }
        return
    }
    throw 'Invalid changelog was accepted.'
}

$body = "`n### 控制中心`n`n- 短槽电量显示`n`n#### 细节`n"
$changelog = "## v0.3.10`n邻版本`n## $tag`n$body  ## 旧版本`n不能出现在正文"
Assert-Notes $changelog $body
Assert-Notes ($changelog.Replace("`n", "`r`n")) ($body.Replace("`n", "`r`n"))
$literal = '- $(throw "正文内容")'
Assert-Notes "## v0.3.10`n邻版本`n## $tag`n$literal" $literal

$headingError = "Expected exactly one release notes heading for $tag."
Assert-Invalid '' $headingError
Assert-Invalid "## v0.3.10`n邻版本`n## $tag 其他内容`n正文" $headingError
Assert-Invalid "## $tag`n第一处`n## v0.3.10`n邻版本`n## $tag`n第二处" $headingError
$emptyError = "Release notes for $tag are empty."
Assert-Invalid "## $tag`r`n `t`r`n## v0.3.0`r`n旧内容" $emptyError
Assert-Invalid "## $tag" $emptyError
'Get-ReleaseNotes tests passed'
