<?php
/* دولة عنوان الإنترنت من جدول محفوظ في الموقع نفسه، فلا يُرسل أي عنوان إلى موقع آخر
   المصدر: ip-location-db (geo-whois-asn-country) برخصة CC0. كل سجل: بداية النطاق بالست عشري ثم رمز الدولة */
function bl_geo(string $ip): string {
    $b = @inet_pton($ip); if ($b === false) return '';
    if (strlen($b) === 16 && str_starts_with($b, str_repeat("\0", 10) . "\xff\xff")) $b = substr($b, 12);
    $w = strlen($b) === 4 ? 8 : 12; $x = substr(bin2hex($b), 0, $w); $r = $w + 2;
    $h = @fopen(__DIR__ . '/assets/app-geo' . ($w === 8 ? 4 : 6) . '.js', 'rb'); if (!$h) return '';
    $lo = 0; $hi = intdiv((int)fstat($h)['size'], $r) - 1; $c = '';
    while ($lo <= $hi) { $m = ($lo + $hi) >> 1; fseek($h, $m * $r); $s = (string)fread($h, $r); if (strcmp(substr($s, 0, $w), $x) <= 0) { $c = substr($s, $w); $lo = $m + 1; } else $hi = $m - 1; }
    fclose($h); return preg_match('/^[A-Z]{2}$/', $c) ? $c : '';
}
