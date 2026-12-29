CP=$(find ~/.gradle .gradle -name '*.jar' | grep -v sources | tr '\n' ':')
j() { echo "=== $*"; javap -cp "$CP" "$@"; }
for c in com.mojang.blaze3d.pipeline.TextureTarget com.mojang.blaze3d.pipeline.MainTarget com.mojang.renderpearl.api.pipeline.UniformType com.mojang.renderpearl.api.buffers.GpuBuffer com.mojang.blaze3d.systems.SamplerCache net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents net.minecraft.world.level.ClipContext 'net.minecraft.world.level.ClipContext$Block' 'net.minecraft.world.level.ClipContext$Fluid' net.minecraft.client.player.LocalPlayer net.minecraft.resources.Identifier; do j $c | grep -vE 'lambda' | head -60; done
j net.minecraft.client.Minecraft | grep -E 'level;|player;|gui;|setOverlayMessage|sendOverlayMessage|getInstance|getCameraEntity'
j net.minecraft.world.entity.player.Player | grep -iE 'message'
echo "=== code"; javap -p -c -cp "$CP" com.mojang.blaze3d.pipeline.RenderTarget | sed -n '/void copyColorFrom(/,/^$/p;/void createBuffers(int, int);$/,/^$/p'
javap -p -c -cp "$CP" com.mojang.blaze3d.systems.RenderSystem | sed -n '/CompiledRenderPipeline getCompiledPipeline(com/,/^$/p'
