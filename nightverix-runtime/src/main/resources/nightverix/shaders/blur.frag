#version 330 core
in vec2 uv;
uniform sampler2D source;
uniform vec2 direction;
out vec4 outputColor;
void main() {
    vec3 total = texture(source, uv).rgb * 0.227027;
    total += texture(source, uv + direction * 1.384615).rgb * 0.316216;
    total += texture(source, uv - direction * 1.384615).rgb * 0.316216;
    total += texture(source, uv + direction * 3.230769).rgb * 0.070270;
    total += texture(source, uv - direction * 3.230769).rgb * 0.070270;
    outputColor = vec4(total, 1.0);
}
