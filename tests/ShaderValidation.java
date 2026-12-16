// Optional offline client-resource checks. Does not start Minecraft or a window.
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.renderer.PostChainConfig;
import com.mojang.blaze3d.pipeline.ShaderSource.CachedIncludeSource;
import net.minecraft.resources.Identifier;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.util.shaderc.ShadercIncludeResolve;
import org.lwjgl.util.shaderc.ShadercIncludeResultRelease;
import org.lwjgl.system.MemoryUtil;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.HashMap;
import java.util.zip.ZipFile;

public class ShaderValidation {
    private static String readSource(Path assets, ZipFile client, String resource) throws Exception {
        Path local = assets.resolve(resource);
        if (Files.isRegularFile(local)) return Files.readString(local);
        var builtin = client.getEntry("assets/" + resource);
        if (builtin == null) throw new IllegalStateException("Missing shader " + resource);
        try (var stream = client.getInputStream(builtin)) {
            return new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    public static void main(String[] args) throws Exception {
        Path assets = Path.of(args[0]).resolve("assets");
        long compiler = Shaderc.shaderc_compiler_initialize();
        long options = Shaderc.shaderc_compile_options_initialize();
        Shaderc.shaderc_compile_options_set_target_env(options,
            Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_2);
        Shaderc.shaderc_compile_options_set_auto_bind_uniforms(options, true);
        Shaderc.shaderc_compile_options_set_auto_map_locations(options, true);
        var compiled = new HashSet<String>();
        var includes = new HashMap<String, CachedIncludeSource>();
        int effects = 0;
        try (var client = new ZipFile(args[1]); var paths = Files.list(assets.resolve("sr/post_effect"));
             var resolver = ShadercIncludeResolve.create((user, requested, type, requesting, depth) -> {
                 String name = MemoryUtil.memUTF8(requested);
                 return includes.computeIfAbsent(name, key -> {
                     try {
                         if (depth > 64) throw new IllegalStateException("Include nesting too deep");
                         var id = Identifier.parse(key);
                         return CachedIncludeSource.create(id, readSource(assets, client,
                             id.getNamespace() + "/shaders/include/" + id.getPath()));
                     } catch (Exception error) {
                         return CachedIncludeSource.createError("Unable to resolve shader include " + key + ": " + error.getMessage());
                     }
                 }).includeResultPtr();
             });
             // Minecraft's cached include results stay alive until all compilation has finished.
             var releaser = ShadercIncludeResultRelease.create((user, result) -> {})) {
            Shaderc.shaderc_compile_options_set_include_callbacks(options, resolver, releaser, 0);
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                var json = JsonParser.parseString(Files.readString(path));
                PostChainConfig.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                for (var entry : json.getAsJsonObject().getAsJsonArray("passes")) {
                    var pass = entry.getAsJsonObject();
                    for (String key : new String[]{"vertex_shader", "fragment_shader"}) {
                        String shader = pass.get(key).getAsString();
                        if (!compiled.add(shader)) continue;
                        String[] parts = shader.split(":", 2);
                        boolean vertex = key.equals("vertex_shader");
                        String resource = parts[0] + "/shaders/" + parts[1] + (vertex ? ".vsh" : ".fsh");
                        String source = readSource(assets, client, resource);
                        long result = Shaderc.shaderc_compile_into_spv(compiler, source,
                            vertex ? Shaderc.shaderc_vertex_shader : Shaderc.shaderc_fragment_shader,
                            shader, "main", options);
                        try {
                            if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                                throw new IllegalStateException(shader + ": " + Shaderc.shaderc_result_get_error_message(result));
                            }
                        } finally {
                            Shaderc.shaderc_result_release(result);
                        }
                    }
                }
                effects++;
            }
        } finally {
            includes.values().forEach(CachedIncludeSource::close);
            Shaderc.shaderc_compile_options_release(options);
            Shaderc.shaderc_compiler_release(compiler);
        }
        if (effects != 6) throw new IllegalStateException("Expected six radiation post effects");
        System.out.println("Client codec accepted all six post effects; compiled " + compiled.size() + " shaders to SPIR-V.");
    }
}
