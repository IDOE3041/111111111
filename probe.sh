CP=$(find ~/.gradle .gradle -name '*.jar' | grep -v sources | tr '\n' ':')
P=net.minecraft.client.renderer
echo "=== sig"; javap -p -cp "$CP" $P.FirstPersonHandsAndItemsRenderer | grep -E 'submit|render'
echo "=== code"; javap -p -c -cp "$CP" $P.GameRenderer | sed -n '/void renderItemInHand(.*;$/,/^$/p'
javap -p -c -cp "$CP" $P.GameRenderer | sed -n '/void bob[A-Za-z]*(.*;$/p'
