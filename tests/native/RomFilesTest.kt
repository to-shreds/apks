package app.familyarcade.nativeengine
import java.io.*
import java.util.zip.*
import java.security.MessageDigest
fun main() {
 val target = File.createTempFile("arcade-test", ".rom")
 val fixture = ByteArray(4096) { (it % 255).toByte() }
 byteArrayOf(0x80.toByte(),0x37,0x12,0x40).copyInto(fixture)
 val hash = MessageDigest.getInstance("SHA-256").digest(fixture).joinToString(""){"%02x".format(it.toInt() and 255)}
 fun zip(vararg names: String): ByteArray {val buf=ByteArrayOutputStream();ZipOutputStream(buf).use{z->for(name in names){z.putNextEntry(ZipEntry(name));z.write(fixture);z.closeEntry()}};return buf.toByteArray()}
 fun accept(data:ByteArray) {check(RomFiles.extract(ByteArrayInputStream(data),target)==hash);check(target.readBytes().contentEquals(fixture));target.delete()}
 fun reject(data:ByteArray) {check(runCatching{RomFiles.extract(ByteArrayInputStream(data),target)}.isFailure);check(!target.exists())}
 accept(fixture);accept(zip("game.z64"));accept(zip("../ignored-path-name.z64"))
 reject(zip("one.z64","two.n64"));reject(zip("game.z64","readme.txt"));reject(ByteArray(4096));reject(fixture.copyOf(3));reject(zip("not-rom.txt"))
 val bad=object:InputStream(){var left=RomFiles.MAX+1;override fun read()=if(left-- > 0)0 else -1;override fun read(b:ByteArray,off:Int,len:Int):Int{if(left<=0)return -1;val n=minOf(len.toLong(),left).toInt();java.util.Arrays.fill(b,off,off+n,0);left-=n;return n}}
 check(runCatching{RomFiles.extract(bad,target)}.isFailure);check(!target.exists())
 println("PASS 9 native ROM input cases: raw, ZIP, path containment, ambiguous ZIP, extraneous entry, bad header, short ROM, unsupported entry, size ceiling")
}
