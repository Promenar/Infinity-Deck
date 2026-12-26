// 光匣的四层圆角玻璃共用同一正交投影。顶层读取品牌原图，底层逐位刻印校验值。
import { etching, shortDigest } from '../lib/package-etch.mjs';

const vs=`#version 300 es
 void main(){
 vec2 p=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.);
 gl_Position=vec4(p,0.,1.);}
 `;
 const fs=`#version 300 es
 precision highp float;
 uniform sampler2D logo,etch;
 uniform vec2 size,view,available;
 uniform float t;
 uniform vec4 state;
 out vec4 fragColor;
 const float PI=3.14159265,TAU=6.28318531;
 float sat(float x){return clamp(x,0.,1.);}
 float sq(float x){return x*x;}
 mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}
 float fall(float x){return exp(-x*x);}
 float sd(vec2 p,float r){vec2 q=abs(p)-(1.-r);return length(max(q,vec2(0)))+min(max(q.x,q.y),0.)-r;}
 float trace(float d,float w,float px){return 1.-smoothstep(w,w+px,abs(d));}
 float noise(vec2 p){vec3 p3=fract(p.xyx*.1031);p3+=dot(p3,p3.yzx+33.33);return fract((p3.x+p3.y)*p3.z);}
 void main(){
 float px=3.26/min(size.x,size.y);
 vec2 xy=(gl_FragCoord.xy-.5*size)*px;
 float a=t*TAU/6.,mac=state.x,open=state.y,check=state.z;
 float az=-.564+.14*view.x-.397*mac+.052*sin(a);
 mat2 R=rot(az);
 float elev=.62+.061*view.y-.033*cos(a)+.056*mac;
 float sn=sin(elev),cs=cos(elev);
 xy.y-=.023*sin(a)+.04;
 vec3 blue=vec3(.10,.57,1.), ice=vec3(.59,.96,1.);
 vec3 warm=vec3(1.,.54,.147);
 vec3 tone=mix(vec3(.03,.82,.97),vec3(.49,.28,1.),mac);
 vec3 col=vec3(0.);
 float spread=.319+.089*open+.018*sin(a);
 for(int i=0;i<4;i++){
   float f=float(i),lev=f-1.5;
   float gap=spread+.028*sin(a+lev*.77);
   float h=gap*lev+.03*check*lev;
   float width=i==3?.957:1.-.018*f;
   float thick=(i==3?.119:.068);
   vec2 r=vec2(xy.x,(h*cs-xy.y)/sn)/width;
   vec2 q=R*r;
   float d=sd(q,.229);
   vec2 b=R*(r-vec2(0.,(thick*cs/sn)/width));
   float bd=sd(b,.229);
   float sigma=px*1.54;
   vec2 gr=max(abs(q)-.771,vec2(.0001))*sign(q);
   vec2 norm=normalize(gr);
   float rim=1.-smoothstep(-sigma*.5,sigma*.6,d);
   float side=1.-smoothstep(-sigma*.5,sigma*.6,bd);
   float angle=atan(q.y,q.x);
   float g=.5+.5*cos(3.*angle+a+.7*lev);
   float gloss=fall((xy.x-.28-.74*cos(a+.51*lev))/.16)+fall((xy.x+.88)/.12);
   float crossL=fall((xy.x-.56-.027*lev)/.025)+fall((xy.x+.915)/.044);
   vec3 tint=mix(blue,tone,.36+.36*g);
   vec3 edge=mix(tint,ice,.22+.53*pow(g,2.));
   float ref=sat(d/max(.00001,d-bd));
   float strip=fall((ref-.18)/.092)+.39*fall((ref-.72)/.066);
   float light=.23+.48*g+.44*gloss+.62*crossL;
   vec3 glass=(.072+.20*sq(ref)+.21*strip)*tint;
   glass+=light*vec3(.62,.84,1.)*(.053+.18*strip);
   glass+=.56*crossL*vec3(.55,.82,1.);
   glass+=.19*gloss*edge+.14*pow(g,6.)*vec3(.79,.50,1.);
   glass+=.09*tint*sq(cos(37.*xy.x+f))*strip;
   if(i==3)glass*=.80;
   col+=tint*.086*light*fall(d/.114);
   col=mix(col,glass+col*.36,side);
   col+=trace(bd,.0014,sigma)*edge*light*(1.-.4*rim);
   vec3 plate;
   if(i<3){
     plate=vec3(.012,.025,.073)+tint*(.043+.080*g)+col.bgr*.26;
     plate+=.10*tint*fall((d+.038)/.048);
     plate+=trace(d+.054,.0014,sigma)*edge*.45;
     plate+=trace(d+.20,.001,sigma)*edge*.16;
     plate+=trace(d+.225,.0009,sigma)*edge*.24;
     vec2 lanes=q;
     float id=floor((lanes.x+1.)*32.);
     float e0=texture(etch,vec2((id+.5)/64.,.25)).r;
     float e1=texture(etch,vec2((id+.5)/64.,.75)).r;
     float bit=mix(e0,e1,mac);
     float tick=trace(fract((lanes.x+1.)*32.)-.5,.094,sigma*28.);
     float stamp=trace(d+.119,.011+bit*.058,sigma);

     float reveal=fall((q.x+.87-1.84*state.w)/.21)*check;
     vec3 gold=mix(ice,warm,sat(.27+.77*bit+reveal));
     plate+=mix(available.x,available.y,mac)*gold*tick*stamp*(.24+bit*.39+reveal*.67)*smoothstep(.59,.81,abs(q.y));
     plate+=gold*(trace(d+.20,.0028,sigma)+trace(d+.057,.0028,sigma))*(check*.52+reveal)*.88;
     vec2 grid=abs(fract(q*14.)-.5);
     plate+=.09*edge*trace(min(grid.x,grid.y),.004,.056);
     float circle=length(q);
     plate+=edge*.74*trace(circle-.535,.004,sigma);
     plate+=edge*.34*trace(circle-.58,.002,sigma);
     plate+=edge*(.058+.13*pow(g,3.))*fall((circle-.56)/.12);
     plate+=.20*gold*trace(fract((angle+PI)*16./PI)-.5,.008,.08)*trace(circle-.645,.043,sigma);
     plate*=.65+.33*smoothstep(-.6,.0,d);
   }else{
     vec2 uv=q*vec2(.5,-.5)+.5;
     vec4 logoSample=texture(logo,uv);vec3 brand=mix(vec3(.059,.084,.169),logoSample.rgb,logoSample.a);
     plate=brand+vec3(.013,.019,.049);
     plate+=.03*tone*(.4+q.y*.48)+.10*tint*fall((d+.015)/.029);
     float band=fall((q.x+q.y*.71+.92+.16*sin(a))/.34);
     plate+=.115*vec3(.42,.75,1.)*band;
     plate+=.032*ice*fall((q.x+.73*q.y+.72+.16*sin(a))/.067);
     plate+=.18*edge*trace(d+.022,.0018,sigma);
   }
   plate+=.055*ice*gloss*fall(d/.096);
   col=mix(col,plate,rim);
   col+=edge*trace(d,.0015,sigma)*(.49+.52*gloss+.56*g);
   col+=tint*light*(.29*fall(d/.011)+.090*fall(d/.071));
   col+=ice*crossL*.51*fall(d/.057);
   col+=warm*check*fall(d/.039)*.24;
 }
 col+=vec3(noise(gl_FragCoord.xy)-.5)/255.;
 fragColor=vec4(col,1.);}
 `;

export function createGlass(gl: WebGL2RenderingContext, icon: HTMLImageElement) {
  const program = gl.createProgram()!;
  for (const [type, src] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]] as const) {
    const shader = gl.createShader(type)!;
    gl.shaderSource(shader, src);
    gl.compileShader(shader);
    gl.attachShader(program, shader);
    gl.deleteShader(shader);
  }
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
    gl.deleteProgram(program);
    throw new Error('光匣着色器链接失败');
  }
  gl.useProgram(program);
  const loc = (name: string) => gl.getUniformLocation(program, name);
  const size = loc('size'), view = loc('view'), time = loc('t');
  const state = loc('state'), available = loc('available');

  function texture(slot: number, name: string, filter: number) {
    gl.activeTexture(gl.TEXTURE0 + slot);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, filter);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, filter);
    for (const axis of [gl.TEXTURE_WRAP_T, gl.TEXTURE_WRAP_S]) {
      gl.texParameteri(gl.TEXTURE_2D, axis, gl.CLAMP_TO_EDGE);
    }
    gl.uniform1i(loc(name), slot);
  }
  texture(0, 'logo', gl.LINEAR);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, icon);
  texture(1, 'etch', gl.NEAREST);

  return {
    update(apk: string, mac: string) {
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.R8, 64, 2, 0, gl.RED, gl.UNSIGNED_BYTE, etching(apk, mac));
      gl.uniform2f(available, shortDigest(apk) ? 1 : 0, shortDigest(mac) ? 1 : 0);
    },
    draw(t: number, x: number, y: number, values: Float32Array) {
      gl.viewport(0, 0, gl.drawingBufferWidth, gl.drawingBufferHeight);
      gl.uniform2f(size, gl.drawingBufferWidth, gl.drawingBufferHeight);
      gl.uniform2f(view, x, y);
      gl.uniform1f(time, t);
      gl.uniform4fv(state, values);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
    },
  };
}
