CP=$(find ~/.gradle .gradle -name '*.jar' | grep -v sources | tr '\n' ':')
P=net.minecraft.client.renderer
m() { echo "=== $1 $2"; javap -p -c -cp "$CP" "$1" | sed -n "/[ .]$2(.*;$/,/^$/p" | grep -E ' (invoke|getfield|putfield|getstatic|new )' | sed -E 's/^ +[0-9]+: //; s/#[0-9]+(, *[0-9]+)? +\/\/ //; s/(net\/minecraft\/|com\/mojang\/)//g' | cut -c1-200; }
for x in render submitFeatures submitEntities executeSolid executeOutline 'lambda\$addMainPass\$0'; do m $P.LevelRenderer "$x"; done
for x in renderLevel render3dHud renderItemInHand; do m $P.GameRenderer "$x"; done
for c in $P.feature.FeatureRenderDispatcher "$P.feature.FeatureRenderDispatcher\$PreparedFrame" $P.SubmitNodeStorage $P.SubmitNodeCollection $P.state.level.ParticlesRenderState; do echo "=== $c"; javap -p -cp "$CP" "$c" | grep -v lambda; done
for x in executeSolid prepareFrame; do m $P.feature.FeatureRenderDispatcher $x; m "$P.feature.FeatureRenderDispatcher\$PreparedFrame" $x; done
