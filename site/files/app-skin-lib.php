<?php
/* تفعيل شكل التطبيق للموقع أو إيقافه: سطر واحد في app/layout.php، يُفحص الملف قبل حفظه */
const BL_SKIN = '<link rel="stylesheet" href="assets/app-skin.css?v=2">';
function bl_skin_code(string $code, bool $on): ?string {
    $code = (string)preg_replace('~<link rel="stylesheet" href="assets/app-skin\.css\?v=\d+">\n?~', '', $code); if (!$on) return $code;
    for ($at = 0; ($p = stripos($code, '</head>', $at)) !== false; $at = $p + 7) {
        $try = substr($code, 0, $p) . BL_SKIN . "\n" . substr($code, $p);
        try { foreach (token_get_all($try, TOKEN_PARSE) as $t) if (is_array($t) && $t[0] === T_INLINE_HTML && str_contains($t[1], BL_SKIN)) return $try; } catch (Throwable $e) {}
    }
    return null;
}
function bl_skin_on(): bool { $f = __DIR__ . '/app/layout.php'; return is_file($f) && str_contains((string)file_get_contents($f), BL_SKIN); }
function bl_skin_set(bool $on): bool {
    $f = __DIR__ . '/app/layout.php'; $old = is_file($f) ? (string)file_get_contents($f) : ''; if ($old === '') return false;
    $new = bl_skin_code($old, $on); if ($new === null) return false; if ($new === $old) return true;
    try { token_get_all($new, TOKEN_PARSE); } catch (Throwable $e) { return false; }
    $t = $f . '.skin'; if (@file_put_contents($t, $new) !== strlen($new)) { @unlink($t); return false; }
    @chmod($t, fileperms($f) & 0777); if (!@rename($t, $f)) { @unlink($t); return false; }
    if (function_exists('opcache_invalidate')) @opcache_invalidate($f, true); return true;
}
