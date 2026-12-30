#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D MaskSampler;
uniform sampler2D DepthSampler;     // 대상의 깊이
uniform sampler2D MainDepthSampler; // 화면 전체의 깊이

layout(std140) uniform MosaicConfig {
    vec4 Screen; // 너비, 높이, 칸 크기, 초기화 깊이값
    vec4 Style;  // x: 1이면 검은색
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// 값이 클수록 카메라에 가깝게 변환
float nearness(float d) {
    return Screen.w < 0.5 ? d : 1.0 - d;
}

// 다른 것에 가려졌는지
bool hidden(vec2 uv, float target) {
#ifdef OCCLUDE
    return nearness(texture(MainDepthSampler, uv).r) > target * 1.01 + 0.000001;
#else
    return false;
#endif
}

bool isTarget(vec2 uv) {
    return texture(MaskSampler, uv).a > 0.05 && !hidden(uv, nearness(texture(DepthSampler, uv).r));
}

void main() {
    float size = Screen.z;
    vec2 cell = floor(texCoord * Screen.xy / size) * size;

    // 원본 셰이더와 동일: 칸 안의 16곳 중 한 곳이라도 대상이면 칸 전체를 모자이크
    vec3 sum = vec3(0.0);
    float count = 0.0;
    float farthest = 1.0e9;
    for (int x = 0; x < 4; x++) {
        for (int y = 0; y < 4; y++) {
            vec2 p = (cell + (vec2(float(x), float(y)) + 0.5) * size / 4.0) / Screen.xy;
            if (isTarget(p)) {
                sum += texture(SceneSampler, p).rgb;
                count += 1.0;
                farthest = min(farthest, nearness(texture(DepthSampler, p).r));
            }
        }
    }

    bool target = isTarget(texCoord);
    if (count == 0.0 && !target) {
        discard;
    }
    // 대상보다 앞에 있는 벽은 덮지 않음
    if (!target && hidden(texCoord, farthest)) {
        discard;
    }
    vec2 center = min(cell + size * 0.5, Screen.xy - 0.5) / Screen.xy;
    vec3 color = isTarget(center) || count == 0.0 ? texture(SceneSampler, center).rgb : sum / count;
    fragColor = vec4(Style.x > 0.5 ? vec3(0.0) : color, 1.0);
}
