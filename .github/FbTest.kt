import com.kazzaz.sat1000.Facebook
fun main(a: Array<String>) { for (u in a) { val i = Facebook.info(u)
  println("== $u\n page=${i.page}\n title=${i.title}\n thumb=${i.thumb.take(80)}\n direct=${i.direct.take(140)}")
  if (i.direct.isNotEmpty()) try { val c = java.net.URL(i.direct).openConnection() as java.net.HttpURLConnection; c.setRequestProperty("User-Agent","VLC/3.0.20 LibVLC/3.0.20"); c.setRequestProperty("Range","bytes=0-99"); println(" video http=${c.responseCode} ${c.contentType} ${c.getHeaderField("Content-Range")}") } catch (e: Exception) { println(" ERR $e") } } }
