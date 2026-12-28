// A living grain: a rounded cube of jelly with a solid cube for a nucleus. The box that carries
// it only bounds it; the fragment stage finds the real surface along the view ray.
const vec3 BIO_TEAL=vec3(.014,.62,.34),BIO_MINT=vec3(.58,1.,.79),BIO_SEED=vec3(1.,.40,.16);
// Signed distance and gradient of a grain, or of two grains still joined by a neck.
float lobe(vec3 p,vec3 h,float r,out vec3 g){
    vec3 q=abs(p)-h+r,m=max(q,0.);
    float l=length(m);
    g=l>.000001?sign(p)*m/l:vec3(0.,sign(p.y),0.);
    return l+min(max(q.x,max(q.y,q.z)),0.)-r;
}
float cellMap(vec3 p,vec3 h,float r,float split,out vec3 g){
    if(split<=.00001)return lobe(p,h,r,g);
    vec3 far3;
    float s=p.y<0.?-1.:1.,y=abs(p.y);
    float a=lobe(vec3(p.x,y-split,p.z),h,r,g),b=lobe(vec3(p.x,y+split,p.z),h,r,far3);
    float k=max(h.y*.06,h.y*1.35-split*1.05),u=max(k-abs(a-b),0.)/k;
    g=normalize(mix(g,far3,.5*u)+vec3(.00007,.00011,.00013));
    g.y*=s;
    return a-u*u*k*.25;
}
// Colour of the grain at a surface point. Everything is in the grain's own axes.
// alive: how much light the grain gives off at rest. detail: 1 while its inside can be resolved.
vec3 cellShade(vec3 p,vec3 n,vec3 rd,vec3 up,vec3 h,float split,float glow,float young,float warm,float seed,float detail,float alive){
    float r=min(h.x,min(h.y,h.z));
    float facing=sat(-dot(n,rd)),rim=pow(1.-facing,2.3);
    float top=.5+.5*dot(n,up);
    vec3 q=p;
    q.y-=split*(p.y<0.?-1.:1.);
    vec3 v=normalize(rd-n*.26)+vec3(.00013,.00017,.00011);
    // Jelly. The longer the way through, the less of the light behind arrives.
    vec3 out3=(h*sign(v)-q)/v;
    float way=max(0.,min(out3.x,min(out3.y,out3.z)))/r;
    float clear=exp(-way*.85),down=pow(max(0.,1.-top),2.);
    vec3 c=BIO_TEAL*(.022+.075*top*top)*(1.-clear*.5)+BIO_TEAL*(.05+.10*max(0.,dot(v,up)))*clear;
    c+=mix(BIO_TEAL,BIO_MINT,.25)*down*(.05+.26*glow);
    // Specks of plasma at two depths: small grains inside the grain.
    if(detail>.05){
        for(int i=0;i<2;i++){
            float f=float(i);
            vec3 s=(q+v*r*(.35+.55*f))/(r*.17),b=floor(s),e=abs(fract(s)-.5);
            float dotIn=step(.86,h21(b.xy+b.z*17.3+seed*31.+f*7.))*(1.-smoothstep(.22,.34,max(e.x,max(e.y,e.z))));
            c+=mix(BIO_TEAL,BIO_MINT,.35)*dotIn*(.16-.07*f)*detail;
        }
    }
    // Nucleus: a solid cube of apricot, shaded like any other grain.
    vec3 at=(h13(seed*97.+3.)-.5)*.34*h,box=vec3(r*(.35+.05*glow));
    vec3 a=(at-q-box*sign(v))/v,b=(at-q+box*sign(v))/v;
    float tn=max(a.x,max(a.y,a.z)),tf=min(b.x,min(b.y,b.z));
    float hit=step(tn,tf)*step(0.,tf);
    vec3 face=-sign(v)*step(a.yzx,a)*step(a.zxy,a),on=(q+v*tn-at)/box,ab=abs(on);
    float lo=min(ab.x,min(ab.y,ab.z)),edge=smoothstep(.72,1.,ab.x+ab.y+ab.z-max(ab.x,max(ab.y,ab.z))-lo);
    float lit=.12+.62*max(0.,dot(face,up))+.26*max(0.,dot(face,-rd));
    vec3 core=mix(vec3(.62,.13,.035),BIO_SEED,sat(lit*1.5))*(lit*(.40+.75*warm)+.30*edge*warm+glow*.75);
    c=mix(c,core*exp(-max(0.,tn)/r*.55)+c*.45,hit*detail);
    float halo=exp(-dot(cross(at-q,v),cross(at-q,v))/(r*r)*3.2);
    vec3 flash=mix(BIO_SEED,mix(BIO_TEAL,BIO_MINT,.55),sat(glow*1.3));
    c+=flash*halo*(.045*warm+.30*glow)*detail;
    c+=flash*(.050*alive+.34*glow)*(.25+.75*warm)*facing*facing*(1.-detail);
    // Membrane. Too small to resolve, a rim becomes an even tint instead of a net of lines.
    float line=mix(.24,rim,.25+.75*detail);
    vec3 skin=mix(BIO_TEAL,BIO_MINT,.12+.58*line+.25*young);
    c+=skin*line*(alive*(.10+.46*top)+1.25*glow+.80*young);
    c+=skin*young*.13;
    float wet=max(0.,dot(reflect(rd,n),up));
    c+=BIO_MINT*(pow(wet,60.)*.95+pow(wet,10.)*.05)*alive*detail;
    return c;
}
