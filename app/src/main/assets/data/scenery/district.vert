#version 300 es
in vec3 a_position;
in vec2 a_texCoord0;
in vec3 a_surface; // baked diffuse, animation/material code, instance
uniform mat4 uCamera;
uniform vec4 uFrame[8];
uniform vec4 uParams[8];
uniform vec4 uStyle; // seconds, wind amplitude, night intensity, contact strength
uniform vec3 uEye;
out vec2 uv;
out vec3 surface;
flat out int effect;
flat out float coverage;

void main() {
    int i = int(a_surface.z);
    vec4 frame = uFrame[i];
    vec4 params = uParams[i];
    float phase = params.z;
    float t = uStyle.x + phase;
    float gain = 1.0;
    vec3 p = a_position;
    p.yz *= params.xy;
    effect = int(a_surface.y);
    coverage = params.w;
    uv = a_texCoord0;
    if (effect == 1) {
        p.x += smoothstep(11.0,19.0,p.y) * sin(t*1.6+p.z*.3) * .55*uStyle.y;
    } else if (effect == 2) {
        p.y += (.22*sin(t)+p.z*.035*cos(t*.8))*uStyle.y;
    } else if (effect == 3) {
        p.x += p.z*.115*sin(t*2.2+p.z)*uStyle.y;
    } else if (effect == 4) {
        gain = .1 + .9*smoothstep(.45,.95,sin(t*2.5));
    } else if (effect == 6) {
        uv.x += mod(phase,8.0)*.125;
    } else if (effect == 7 || effect == 8) {
        uv.x += mod(phase+float(effect-7),3.0)*.125;
    } else if (effect == 11) {
        uv.x += mod(phase,4.0)*.125;
    } else if (effect == 9) {
        float ad = mod(phase+floor(uStyle.x/6.0),4.0);
        uv.x += ad*.125;
    }
    p.xz = frame.xy + mat2(frame.z,-frame.w,frame.w,frame.z)*p.xz;
    surface = vec3(a_surface.x,gain,length(p-uEye));
    gl_Position = uCamera*vec4(p,1.0);
}
