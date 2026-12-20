function Assert-EvidenceJsonUnique([string]$Json) {
    function Visit-EvidenceJson($Element) {
        if ($Element.ValueKind -eq [System.Text.Json.JsonValueKind]::Object) {
            $seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::OrdinalIgnoreCase)
            foreach ($property in $Element.EnumerateObject()) {
                if (-not $seen.Add($property.Name)) { throw 'Duplicate evidence field' }
                Visit-EvidenceJson $property.Value
            }
        } elseif ($Element.ValueKind -eq [System.Text.Json.JsonValueKind]::Array) {
            foreach ($item in $Element.EnumerateArray()) { Visit-EvidenceJson $item }
        }
    }
    $document = [System.Text.Json.JsonDocument]::Parse($Json)
    try { Visit-EvidenceJson $document.RootElement } finally { $document.Dispose() }
}
