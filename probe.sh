JAR=$(find ~/.gradle .gradle -name 'minecraft-clientonly-deobf-26.3.jar' | head -1)
CP=$(find ~/.gradle .gradle -name '*.jar' | grep -v sources | tr '\n' ':')
j() { echo "=== $*"; javap -cp "$CP" "$@"; }
for c in com.mojang.renderpearl.api.commands.RenderPass com.mojang.renderpearl.api.commands.CommandEncoder com.mojang.renderpearl.api.pipeline.RenderPipeline 'com.mojang.renderpearl.api.pipeline.RenderPipeline$Builder' com.mojang.renderpearl.api.pipeline.BindGroupLayout 'com.mojang.renderpearl.api.pipeline.BindGroupLayout$Builder' com.mojang.renderpearl.api.device.GpuDevice com.mojang.blaze3d.systems.RenderSystem com.mojang.blaze3d.pipeline.RenderTarget com.mojang.blaze3d.buffers.Std140Builder com.mojang.blaze3d.buffers.Std140SizeCalculator net.minecraft.client.renderer.RenderPipelines net.minecraft.client.renderer.state.level.CameraRenderState net.minecraft.client.renderer.state.level.LevelRenderState net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState net.minecraft.client.renderer.entity.state.EntityRenderState net.minecraft.client.KeyMapping 'net.minecraft.client.KeyMapping$Category'; do j $c; done
for m in integrate3DHudDepth renderLevel; do echo "=== code $m"; javap -p -c -cp "$CP" net.minecraft.client.renderer.GameRenderer | sed -n "/ void $m(/,/^$/p"; done
echo "=== code PostPass"; javap -p -c -cp "$CP" net.minecraft.client.renderer.PostPass
echo "=== snippets"; javap -p -c -cp "$CP" net.minecraft.client.renderer.RenderPipelines | grep -B3 -A14 'screenquad' | head -80
unzip -l "$JAR" | grep -E 'screenquad|blit_screen|integrate|post/blit'
for f in $(unzip -Z1 "$JAR" | grep -E 'shaders/.*(screenquad|post/blit)'); do echo "=== $f"; unzip -p "$JAR" $f; done
