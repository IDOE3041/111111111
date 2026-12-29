#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
#ifndef HAND
uniform sampler2D MaskSampler;
#endif

layout(std140) uniform MosaicConfig {
    vec4 Screen; // 너비, 높이, 칸 크기, 초기화 깊이값
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

bool isTarget(vec2 uv) {
#ifdef HAND
    // 손 깊이 버퍼에는 손과 든 아이템만 그려짐
    return abs(texture(DepthSampler, uv).r - Screen.w) > 0.0000001;
#else
    return texture(MaskSampler, uv).a > 0.05;
#endif
}

// 값이 클수록 카메라에 가깝게 변환
float nearness(vec2 uv) {
    float d = texture(DepthSampler, uv).r;
    return Screen.w < 0.5 ? d : 1.0 - d;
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
                farthest = min(farthest, nearness(p));
            }
        }
    }

    bool target = isTarget(texCoord);
    if (count == 0.0 && !target) {
        discard;
    }
#ifndef HAND
    // 대상보다 앞에 있는 벽은 덮지 않음
    if (!target && nearness(texCoord) > farthest * 1.02) {
        discard;
    }
#endif
    vec2 center = min(cell + size * 0.5, Screen.xy - 0.5) / Screen.xy;
    vec3 color = isTarget(center) || count == 0.0 ? texture(SceneSampler, center).rgb : sum / count;
    fragColor = vec4(color, 1.0);
}
