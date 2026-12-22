#version 300 es
precision highp float;
in vec2 uv;
in vec3 surface;
flat in int effect;
flat in float coverage;
uniform sampler2D uAtlas;
uniform vec4 uStyle;
uniform vec4 uHaze;
layout(location=0) out vec4 color;
layout(location=1) out vec4 bloom;

void main() {
    vec4 tex = texture(uAtlas,uv,effect >= 7 ? -.45 : 0.0);
    if (abs(coverage)<1.0) {
        float noise = fract(52.982 * fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))));
        if (coverage >= 0.0 ? noise >= coverage : noise < 1.0+coverage) discard;
    }
    if (effect == 5) {
        color = vec4(tex.rgb,tex.a*uStyle.w);
        bloom = vec4(0.0);
        return;
    }
    float d = surface.z;
    float haze = 1.0-exp(-uHaze.w*d);
    vec3 light = (effect == 6 || effect == 11) ? vec3(1.0,.76,.43) : tex.rgb;
    light *= tex.a * surface.y*uStyle.z * (1.0-smoothstep(280.0,1450.0,d));
    vec3 base = tex.rgb*surface.x;
    if (uStyle.z>0.0) base *= vec3(.11,.15,.25);
    color = vec4(mix(base+light,uHaze.rgb,haze),1.0);
    bloom = vec4(light*(1.0-haze)*(1.0-smoothstep(160.0,800.0,d)),1.0);
}
