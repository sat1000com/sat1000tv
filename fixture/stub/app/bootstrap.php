<?php /* بديل مصغّر لنواة الموقع لاختبار app-login.php */
function db(){static $d;if(!$d){$d=new PDO('sqlite:'.sys_get_temp_dir().'/stub.db');$d->setAttribute(3,2);$d->setAttribute(19,2);$d->exec('CREATE TABLE IF NOT EXISTS settings(k PRIMARY KEY,v);CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY,name,email UNIQUE,status,phone,phone_verified,password,pass_set,role,city,home_site,bio,created_at,last_login,avatar,country,signup_src);CREATE TABLE IF NOT EXISTS ip_bans(ip);');if(!$d->query('SELECT COUNT(*) FROM users')->fetchColumn())$d->exec("INSERT INTO users(id,name,email,status) VALUES(1,'أيمن','a@b.c','active'),(2,'موقوف','x@y.z','banned')");}return $d;}
function q($s,$p=[]){$x=db()->prepare($s);$x->execute($p);return $x;} function one($s,$p=[]){return q($s,$p)->fetch()?:null;} function val($s,$p=[]){return q($s,$p)->fetchColumn();}
function insert($t,$d){q("INSERT INTO $t(".implode(',',array_keys($d)).') VALUES('.implode(',',array_fill(0,count($d),'?')).')',array_values($d));}
function security_headers(){header("Content-Security-Policy: default-src 'self'; style-src 'self' 'unsafe-inline'; form-action 'self'");} function is_installed(){return true;} function client_ip(){return '1';} function rate_limit($a,$b,$c){return true;}
function start_session(){session_name('BLDSID');session_start();} function user(){return empty($_SESSION['uid'])?null:one("SELECT * FROM users WHERE id=? AND status='active'",[$_SESSION['uid']]);}
function csrf_token(){return $_SESSION['csrf']??=bin2hex(random_bytes(8));} function csrf_field(){return '<input type="hidden" name="_csrf" value="'.csrf_token().'">';} function csrf_check(){if(($_POST['_csrf']??'')!==csrf_token()){http_response_code(419);exit;}}
function login_user($u){session_regenerate_id(true);$_SESSION['uid']=(int)$u['id'];} function google_on(){return true;}

function setting($k,$d=null){$v=val('SELECT v FROM settings WHERE k=?',[$k]);return $v===false?$d:$v;} function set_setting($k,$v){q('REPLACE INTO settings VALUES(?,?)',[$k,$v]);} function is_admin(){return user()&&user()['id']==1;}
function site_base_url(){return 'http://127.0.0.1:8097';} $GLOBALS['CFG']=['fb_graph_base'=>'http://127.0.0.1:8098/graph.php'];
function money($p,$c=null){return number_format((float)$p).' <span>$</span>';} function img_url($f){return 'uploads/'.$f;}
require_once __DIR__.'/updater.php';
