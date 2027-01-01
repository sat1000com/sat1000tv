<?php
/* من شاهد الإعلان. يُسجَّل عند فتح صفحة الإعلان في الموقع أو التطبيق، ويراه المدير العام وحده من app-seen.php
   العضو باسمه، والضيف بلا اسم. لا يُحفظ عنوان إنترنت ولا رقم هاتف. يُمحى السجل بعد 90 يوماً من آخر مشاهدة */
function seen_db(): void {
    try { q('SELECT ad_id FROM ad_seen LIMIT 1'); return; } catch (Throwable $e) {}
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    db()->exec("CREATE TABLE IF NOT EXISTS ad_seen (ad_id INT NOT NULL, who CHAR(24) NOT NULL, uid INT NOT NULL DEFAULT 0, src CHAR(3) NOT NULL, dev VARCHAR(60) NOT NULL DEFAULT '', n INT NOT NULL DEFAULT 1, first_at INT NOT NULL, last_at INT NOT NULL, PRIMARY KEY (ad_id, who)" . ($my ? ', KEY k_last (last_at)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ')'));
}
/** $v رقم الجهاز العشوائي من التطبيق، أو فارغ من المتصفح */
function seen_add(int $ad, string $v, int $uid, bool $boss): void {
    try {
        $ua = (string)($_SERVER['HTTP_USER_AGENT'] ?? '');
        if ($ad < 1 || $boss || !empty($_SESSION['imp']) || $ua === '' || preg_match('/bot|crawl|spider|slurp|preview|lighthouse|headless|facebookexternalhit|python|curl|wget/i', $ua)) return;
        $a = one("SELECT user_id FROM ads WHERE id = ? AND status IN ('active','sold')", [$ad]); if (!$a || ($uid > 0 && (int)$a['user_id'] === $uid) || !rate_limit('seen', 600, 3600)) return;
        seen_db(); $now = time(); $app = preg_match('/^[a-f0-9]{32}$/', $v) === 1; $dev = '';
        if ($app) { $id = substr(hash('sha256', 'baladna-visit|' . $v), 0, 24); try { $dev = (string)val('SELECT dev FROM stat_visits WHERE vid = ? ORDER BY day DESC LIMIT 1', [$id]); } catch (Throwable $e) {} }
        // بصمة لا تُعاد إلى أصلها، تتغيّر كل شهر، فقط كي لا يُعد الضيف نفسه مرتين
        else { $salt = (string)setting('seen_salt', ''); if ($salt === '') { $salt = bin2hex(random_bytes(16)); set_setting('seen_salt', $salt); }
            $id = substr(hash('sha256', 'baladna-seen|' . $salt . '|' . date('Ym') . '|' . client_ip() . '|' . $ua), 0, 24); }
        $who = $uid > 0 ? 'u' . $uid : $id; $r = q('SELECT last_at FROM ad_seen WHERE ad_id = ? AND who = ?', [$ad, $who])->fetch();
        if ($r) { $again = $now - (int)$r['last_at'] > 1800; q('UPDATE ad_seen SET last_at = ?, src = ?, dev = CASE WHEN ? <> \'\' THEN ? ELSE dev END' . ($again ? ', n = n + 1' : '') . ' WHERE ad_id = ? AND who = ?', [$now, $app ? 'app' : 'web', $dev, $dev, $ad, $who]); }
        else q('INSERT INTO ad_seen (ad_id, who, uid, src, dev, n, first_at, last_at) VALUES (?, ?, ?, ?, ?, 1, ?, ?)', [$ad, $who, $uid, $app ? 'app' : 'web', $dev, $now, $now]);
        if (random_int(1, 300) === 1) q('DELETE FROM ad_seen WHERE last_at < ?', [$now - 90 * 86400]);
    } catch (Throwable $e) { error_log('app-seen add: ' . $e->getMessage()); }
}
