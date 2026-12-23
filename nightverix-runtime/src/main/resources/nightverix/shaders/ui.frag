#version 330 core
in vec2 fragmentLocal;
flat in vec2 fragmentHalf;
flat in vec3 fragmentShape;
in vec4 fragmentColor;
uniform sampler2D atlas;
uniform sampler2D logo;
uniform sampler2D backdrop;
uniform vec2 viewport;
out vec4 outputColor;
float boxDistance() {
    vec2 q = abs(fragmentLocal) - fragmentHalf + vec2(fragmentShape.x);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - fragmentShape.x;
}
void main() {
    int kind = int(fragmentShape.z + 0.5);
    if (kind == 3) {
        float distance = texture(atlas, fragmentLocal).r - 0.5;
        float alpha = clamp(distance * fragmentShape.y + 0.5, 0.0, 1.0);
        outputColor = vec4(fragmentColor.rgb, fragmentColor.a * alpha);
        return;
    }
    if (kind == 4) {
        outputColor = texture(logo, fragmentLocal) * fragmentColor;
        return;
    }
    float distance = boxDistance();
    float coverage = clamp(0.5 - distance, 0.0, 1.0);
    if (kind == 1) coverage *= clamp(0.5 + distance + fragmentShape.y, 0.0, 1.0);
    if (kind == 2) {
        float fade = 1.0 - smoothstep(-fragmentShape.y, fragmentShape.y, distance);
        coverage = fade * fade;
    }
    if (kind == 5) {
        vec3 behind = texture(backdrop, gl_FragCoord.xy / viewport).rgb;
        outputColor = vec4(mix(behind, fragmentColor.rgb, fragmentColor.a), coverage * fragmentShape.y);
        return;
    }
    outputColor = vec4(fragmentColor.rgb, fragmentColor.a * coverage);
}
