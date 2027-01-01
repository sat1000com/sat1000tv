<?php
/* ملف تصميم صفحة الإعلان، أو ملف فارغ إن أعاد المدير الشكل السابق من app-skin.php */
require __DIR__ . '/app/bootstrap.php';
header('Content-Type: text/javascript; charset=utf-8'); header('X-Content-Type-Options: nosniff'); header('Cache-Control: no-cache'); header('X-LiteSpeed-Cache-Control: no-cache');
$f = __DIR__ . '/assets/app-ad.js'; $old = !is_installed() || setting('bl_ad_old', '') === '1'; $tag = '"' . ($old ? 'old' : 'ad-' . @filemtime($f) . '-' . @filesize($f)) . '"'; header('ETag: ' . $tag);
if (trim(str_replace('W/', '', (string)($_SERVER['HTTP_IF_NONE_MATCH'] ?? ''))) === $tag) { http_response_code(304); exit; }
if (!$old) readfile($f);
