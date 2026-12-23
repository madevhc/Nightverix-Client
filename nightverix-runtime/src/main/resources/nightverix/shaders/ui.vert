#version 330 core
layout(location = 0) in vec2 position;
layout(location = 1) in vec2 local;
layout(location = 2) in vec2 halfSize;
layout(location = 3) in vec3 shape;
layout(location = 4) in vec4 color;
uniform vec2 viewport;
out vec2 fragmentLocal;
flat out vec2 fragmentHalf;
flat out vec3 fragmentShape;
out vec4 fragmentColor;
void main() {
    fragmentLocal = local;
    fragmentHalf = halfSize;
    fragmentShape = shape;
    fragmentColor = color;
    gl_Position = vec4(position.x / viewport.x * 2.0 - 1.0,
                       1.0 - position.y / viewport.y * 2.0, 0.0, 1.0);
}
