// Optional offline client-resource checks. Does not start Minecraft or a window.
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.renderer.PostChainConfig;
import org.lwjgl.util.shaderc.Shaderc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.zip.ZipFile;

public class ShaderValidation {
    public static void main(String[] args) throws Exception {
        Path assets = Path.of(args[0]).resolve("assets");
        long compiler = Shaderc.shaderc_compiler_initialize();
        long options = Shaderc.shaderc_compile_options_initialize();
        Shaderc.shaderc_compile_options_set_target_env(options,
            Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_2);
        Shaderc.shaderc_compile_options_set_auto_bind_uniforms(options, true);
        Shaderc.shaderc_compile_options_set_auto_map_locations(options, true);
        var compiled = new HashSet<String>();
        int effects = 0;
        try (var client = new ZipFile(args[1]); var paths = Files.list(assets.resolve("sr/post_effect"))) {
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
                        Path local = assets.resolve(resource);
                        String source;
                        if (Files.isRegularFile(local)) {
                            source = Files.readString(local);
                        } else {
                            var builtin = client.getEntry("assets/" + resource);
                            if (builtin == null) throw new IllegalStateException("Missing shader " + resource);
                            source = new String(client.getInputStream(builtin).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                        }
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
            Shaderc.shaderc_compile_options_release(options);
            Shaderc.shaderc_compiler_release(compiler);
        }
        if (effects != 6) throw new IllegalStateException("Expected six radiation post effects");
        System.out.println("Client codec accepted all six post effects; compiled " + compiled.size() + " shaders to SPIR-V.");
    }
}
