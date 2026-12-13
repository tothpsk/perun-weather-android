MAIN='app/src/main/java/sk/perun/weather/ui/Gdacs.kt'
TEST='app/src/test/java/sk/perun/weather/ui/GdacsTest.kt'
def edit(path,old,new):
    with open(path,encoding='utf-8') as f: s=f.read()
    assert s.count(old)==1,(path,s.count(old))
    with open(path,'w',encoding='utf-8',newline='\n') as f: f.write(s.replace(old,new))
    print('edited',path)
edit(MAIN,r"""private fun cachedGdacsText(url: String): String = String(NetCache.read(url,GdacsCacheSeconds,honourInvalidation=true) ?: fetchBytes(url),Charsets.UTF_8)
""",r"""/** A list without events comes as HTTP 204 with no body, which fetchBytes reports as a failure ("HTTP 204"). */
internal fun gdacsNoContent(e: Throwable): Boolean = generateSequence(e) { it.cause }.take(5).any { it.message=="HTTP 204" }
/** The cached or fetched answer; empty for a list without events. */
private fun cachedGdacsText(url: String): String {
    NetCache.read(url,GdacsCacheSeconds,honourInvalidation=true)?.let { return String(it,Charsets.UTF_8) }
    return try { String(fetchBytes(url),Charsets.UTF_8) } catch (e: Exception) { if (gdacsNoContent(e)) "" else throw e }
}
""")
edit(TEST,r"""    @Test fun settingsDefaults() {
""",r"""    @Test fun noContentIsAnEmptyList() {
        // Seen on 11 December 2026: no volcano in 30 days, HTTP 204 and no body.
        assertTrue(gdacsNoContent(IllegalStateException("HTTP 204")))
        assertTrue(gdacsNoContent(RuntimeException("wrapped",IllegalStateException("HTTP 204"))))
        assertFalse(gdacsNoContent(IllegalStateException("HTTP 500")))
        assertFalse(gdacsNoContent(java.io.IOException("timeout")))
        assertFalse(gdacsNoContent(RuntimeException()))
    }

    @Test fun settingsDefaults() {
""")
