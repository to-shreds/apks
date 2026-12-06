// SPDX-License-Identifier: GPL-3.0-or-later
package app.familyarcade.nativeengine
import java.io.*
import java.security.MessageDigest
import java.util.zip.ZipInputStream
object RomFiles {
 const val MAX=64L*1024*1024
 private val extensions=setOf("z64","n64","v64")
 fun extract(source:InputStream, target:File):String {
  try {
   BufferedInputStream(source).use { stream ->
    stream.mark(8)
    val a=stream.read();val b=stream.read();stream.reset()
    if(a==0x50&&b==0x4b){
     ZipInputStream(stream).use { zip ->
      var found=false;var entries=0;var entry=zip.nextEntry
      while(entry!=null){
       require(++entries<=16){"ZIP contains too many entries"}
       if(!entry.isDirectory&&entry.name.substringAfterLast('.').lowercase() in extensions){
        require(!found){"ZIP must contain exactly one N64 game"}
        copy(zip,target);found=true
       }else if(!entry.isDirectory){throw IOException("ZIP must contain only one N64 ROM")}
       zip.closeEntry();entry=zip.nextEntry
      }
      require(found){"No N64 ROM in ZIP"}
     }
    }else copy(stream,target)
   }
   require(target.length()>=4096){"ROM is too small"}
   val md=MessageDigest.getInstance("SHA-256")
   FileInputStream(target).use { raw ->
    val magic=ByteArray(4);require(raw.read(magic)==4)
    val signature=magic.joinToString(""){"%02x".format(it.toInt() and 255)}
    require(signature in setOf("80371240","37804012","40123780")){"Not a Nintendo 64 ROM"}
    md.update(magic);val buffer=ByteArray(65536);while(true){val n=raw.read(buffer);if(n<0)break;md.update(buffer,0,n)}
   }
   return md.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
  }catch(e:Exception){target.delete();throw e}
 }
 private fun copy(input:InputStream,target:File){FileOutputStream(target).use { out ->
  val buffer=ByteArray(65536);var count=0L;while(true){val n=input.read(buffer);if(n<0)break;count+=n;require(count<=MAX){"N64 ROM exceeds 64 MB"};out.write(buffer,0,n)};out.fd.sync()
 }}
}
