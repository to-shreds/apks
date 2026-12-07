package android.content.res;
import java.io.*;import java.nio.file.*;
/** Test-only adapter for Android's bundled assets. */
public final class AssetManager {private final Path root;public AssetManager(String root){this.root=Paths.get(root);}public InputStream open(String file)throws IOException{return Files.newInputStream(root.resolve(file));}}
