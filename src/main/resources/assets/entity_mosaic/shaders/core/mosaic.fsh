#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform MosaicConfig {
    vec4 Screen;      // 너비, 높이, 칸 크기, 영역 수
    vec4 Rects[128];  // x0, y0, x1, y1 (픽셀)
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    float size = Screen.z;
    vec2 cell = floor(texCoord * Screen.xy / size) * size;
    int count = int(Screen.w);
    for (int i = 0; i < count; i++) {
        vec4 r = Rects[i];
        // 영역에 걸친 칸은 통째로 모자이크
        if (cell.x < r.z && cell.x + size > r.x && cell.y < r.w && cell.y + size > r.y) {
            vec2 center = min(cell + size * 0.5, Screen.xy - 0.5);
            fragColor = vec4(texture(InSampler, center / Screen.xy).rgb, 1.0);
            return;
        }
    }
    discard;
}
