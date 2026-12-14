package com.whitecloud233.modid.omniparticles.elements.client;

import com.whitecloud233.modid.omniparticles.elements.Reaction;

/** Bedrock reaction signatures in world units: timed silhouettes and original ink triplets. */
final class ReactionGeometry {
    private static final double TAU=Math.PI*2;
    // Original ink triplets indexed by stable visual ID, never by enum declaration order.
    private static final int[][] INKS={
        {0x66B3F5,0xEDF7FF,0xFFF5DB},{0x855CFF,0xFF6624,0xF0E6FF},{0xFF425C,0x33DB99,0xF5FFF7},
        {0xFF6B14,0x47DB75,0xFFD65C},{0xED8C1A,0x1F4DB8,0xC275FF},{0x1480DB,0x70F2FF,0xFFFFFF},
        {0x0A52BD,0x47B8F0,0xEBFCFF},{0x42D185,0x248FD6,0xFFD466},{0xF59417,0x0D6BC2,0xFFDE6B},
        {0xAD3DF5,0xFF4770,0xFFFFFF},{0x7061FF,0x47CC70,0xFFCC57},{0xAD66FA,0x5270FF,0xEDCCFF},
        {0xFF5275,0x4DDB85,0xFFED9E},{0xB857FF,0xFFC442,0xF5E0FF},{0x42BD70,0xFFB024,0xFFE68C}
    };
    record Cell(double x,double y,double z,double width,double height,double depth,int ink,float alpha) {}
    static double span(Reaction id) { return id.visual().seconds(); }

    static Cell sample(Reaction kind,int id,double age,double radius) {
        double t=clamp(age/span(kind)), u=(id%32)/31d, lane=id/32, s=noise(id*13+5), h=noise(id*29+17);
        double a=u*TAU+.31*lane;
        double x,y,z,w=.07,d=.07,dy=.07,opacity=(1-smooth(.68,1,t));
        int ink=INKS[kind.visual().id()][(id/24)%3];
        switch(kind) {
            case FLASH_BOIL -> {
                if(id<64) {
                    double layer=id/16,boil=smooth(.14,.34,age);
                    a=id%16*TAU/16d+.2*layer;
                    double r=radius*(.15+.17*layer)*ease(age/.16);
                    x=Math.cos(a)*r;z=Math.sin(a)*r;y=.125+layer*.025+boil*(.37+.875*s);
                    w=d=.21*(1-boil*.7);dy=.075*(1-boil*.7);opacity=1-smooth(.26,.36,age);
                    ink=blend(0x1A70E6,0xEDF7FF,boil);
                } else if(id<160) {
                    double q=clamp((age-.1-h*.34)/.7);
                    if(q==0 || q==1) return null;
                    double top=ease(q)*radius*.95*(.6+.4*s);
                    double curl=smooth(.55,1,q), r=radius*(.07+.11*q+.09*s+curl*.2);
                    a=s*TAU+top*1.12+age*2.5;
                    x=Math.cos(a)*r; z=Math.sin(a)*r; y=.1875+top-curl*.625;
                    w=d=.055+.03*q;dy=.14+.16*q;opacity=.72*(1-q*q*q);
                    ink=blend(0xA8D1FA,0xF7FAFF,q);
                } else if(id<208) {
                    double ring=id<184?0:1,q=clamp((age-.2-ring*.18)/.62);
                    if(q==0 || q==1) return null;
                    a=(id-160)%24*TAU/24d+ring*.13+q*(ring==0?1.2:-1.2);
                    double r=radius*(.12+.55*ease(q));
                    x=Math.cos(a)*r; z=Math.sin(a)*r; y=radius*(.42+.3*ring)+Math.sin(a*3+age*9)*.125;
                    w=d=.18*(1-.5*q); dy=.10;opacity=1-q;
                } else {
                    double q=clamp((age-.1-s*.22)/.62);
                    if(q==0 || q==1) return null;
                    double r=radius*(id<224?.22:(.78+.22*h));
                    x=Math.cos(a)*r;z=Math.sin(a)*r;y=.12+(radius*.70+.875*h)*(1-q*q);
                    w=.09;dy=.17;ink=id<224?0xFFF5BC:0x90D6FF;opacity=1-q;
                }
            }
            case OVERLOAD_ARC -> {
                double q=clamp((age-.12)/.22);
                if(id<48) {
                    if(q>=1) return null;
                    double r=(age<.12?radius*.45*(1-sq(clamp(age/.12)))+.156:.156+radius*.3*ease(q));
                    a=id*2.399963; double v=(id+.5)/24-1, hit=Math.sqrt(1-v*v);
                    x=Math.cos(a)*r*hit;z=Math.sin(a)*r*hit;y=1.125+r*v;w=d=dy=.14*(1-q);
                } else if(id<208) {
                    double whip=(id-48)/20, j=(id-48)%20/19d;
                    if(age<.12 || j>(age-.12)/.2) return null;
                    a=whip*TAU/8+.35*Math.sin(whip*4.7);
                    double r=radius*j, k=(s-.5)*.3*Math.sin(j*Math.PI);
                    x=Math.cos(a)*r+k;z=Math.sin(a)*r-k;y=1.125*(1-j)+radius*.72*Math.sin(j*Math.PI);
                    w=d=.14-.075*j;dy=.16;opacity=1-smooth(.45,.8,age);
                } else {
                    if(age<.12) return null;
                    a=(id-208)*TAU/48;double r=radius*(.2+.85*ease((age-.12)/.6));
                    x=Math.cos(a)*r;z=Math.sin(a)*r;y=.087+.38*s*Math.sin(q*Math.PI);w=d=.11;dy=.07;ink=0xFF882A;
                }
            }
            case PISTON_BURST -> {
                double wall=id/52,j=(id%52)/52d,q=clamp((t-wall*.12)/.42);
                if(q==0) return null;double phi=j*TAU;double side=Math.max(Math.abs(Math.cos(phi)),Math.abs(Math.sin(phi)));
                double r=(.47+.22*wall)*(.55+.45*ease(q));
                x=Math.cos(phi)/side*r;y=1+Math.sin(phi)/side*r;z=3.5*(1-.16*wall)*ease(q);w=d=dy=.13;
            }
            case PYRO_SPORE -> {
                if(t<.15 && (id&3)!=0) return null;
                double q=clamp((t-(lane%3)*.12)*1.5), r=radius*ease(q)*(.35+.54*s);
                x=Math.cos(a)*r;z=Math.sin(a)*r;y=.25+Math.sin(q*Math.PI)*(1.9+h*.6);w=d=.10;dy=.19;
            }
            case THERMAL_SHATTER -> {
                double r=radius*ease(t*1.8)*(.38+.6*h);
                x=Math.cos(a)*r;z=Math.sin(a)*r;y=.20+(id%4)*.29*Math.sin(Math.PI*t)*(.4+s);w=.095;dy=.18;d=.11;
            }
            case ELECTRO_CONDUCT -> {
                double pulse=(age*5.0)%1;
                double spread=radius*(.16+.50*u)*ease(pulse);
                a=TAU*lane/8+.16*Math.sin(id*.7+age*54);
                x=Math.cos(a)*spread;z=Math.sin(a)*spread;y=.33+.76*Math.sin(u*Math.PI)+.12*s;w=.075;dy=.055;d=.18;
                opacity*=1-pulse*.55;
            }
            case HYDRO_HAMMER -> {
                double col=id/12-5.5,v=(id%12)/11d;
                if(id>=144) {col=(id%31-15)*.2;v=.68+h*.31;}
                double front=radius*ease(t*1.2), tall=(1.88+.18*Math.sin(col*.9+age*9))*smooth(0,.16,t)*(1-.75*smooth(.72,1,t));
                x=col*.275; if(v<.64){y=v/.64*tall;z=front-.56*sq(1-v/.64);}else{
                    double theta=(v-.64)/.36*2.5;
                    y=tall+Math.sin(theta)*.44-(1-Math.cos(theta))*.44;
                    z=front+Math.sin(theta)*.5+(1-Math.cos(theta))*.125;
                }
                y=Math.max(.06,y);w=.145;dy=.14;d=.13;ink=v<.64?blend(0x053394,0x1A94E0,v/.64):blend(0x61D1F5,0xF7FFFF,(v-.64)/.36);
            }
            case VERDANT_BLOOM -> {
                if(id<64) {
                    double q=clamp(age/.36-u*.3);if(q==1) return null;
                    a=id%4*TAU/4+u*2.6+q*4.5;double r=radius*(1-q)*(.45+.55*u)+.1875;
                    x=Math.cos(a)*r;z=Math.sin(a)*r;y=.08+.065*Math.sin(u*9+age*14);w=d=.16;dy=.06;ink=0x1475D6;
                } else {
                    if(age<.14) return null;
                    int petal=(id-64)/16%8,cell=(id-64)%16;
                    double lift=ease((age-.22)/.42), reach=(cell/4+.6)/4, lean=.12+lift*(.78+.5*(petal%2))*(1.18-reach*.5);
                    a=petal*TAU/8;
                    double len=Math.max(1.5,radius*.6)*ease((age-.14)*3);
                    double side=(cell%4/1.5-1)*len*.135*Math.sin(reach*Math.PI*.82+.2);
                    double r=.16+len*reach*Math.sin(lean);
                    x=Math.cos(a)*r-Math.sin(a)*side;z=Math.sin(a)*r+Math.cos(a)*side;y=.19+len*reach*Math.cos(lean);
                    w=d=.125;dy=.09;ink=blend(0x1A9E75,0xA8FFB8,reach);
                }
            }
            case QUICKSAND_FREEZE,GILDED_COCOON -> {
                double r=(kind==Reaction.GILDED_COCOON ? .86 : radius)*(.42+.55*u);
                double coil=a+t*4.5;
                x=Math.cos(coil)*r;z=Math.sin(coil)*r;y=kind==Reaction.GILDED_COCOON?.15+lane*.24+Math.sin(t*Math.PI)*.25:.05+.19*s*Math.sin(Math.PI*t);
                w=d=.085;dy=.13;
            }
            case RAILGUN_BOOST -> {
                double r=(.26+.11*lane)*(1-t*.5);
                x=Math.cos(a+age*13)*r;y=.9+Math.sin(a+age*13)*r;z=radius*u*ease(t*2);
                w=dy=.075;d=.28;
            }
            case CATALYZE_SURGE,PIEZOELECTRIC -> {
                double wave=kind==Reaction.PIEZOELECTRIC?((age/.8)%1):t;
                double r=radius*(.18+.72*ease(wave))*(.70+.3*s);
                x=Math.cos(a)*r;z=Math.sin(a)*r;y=.09+.85*(lane%3)*Math.sin(wave*Math.PI);w=d=.10;dy=.075;opacity*=1-.5*wave;
            }
            case SPORE_SCATTER -> {
                a=id*2.399963;double r=radius*ease(t)*(.2+.8*s);
                x=Math.cos(a)*r;z=Math.sin(a)*r;y=.1+(1.8+.7*h)*Math.sin(t*Math.PI);w=d=.065;dy=.14;
            }
            case CRYSTAL_SHATTER -> {
                a=(u-.5)*Math.PI*.8;double r=radius*ease(t)*(.35+.65*h);
                x=Math.sin(a)*r;z=Math.cos(a)*r;y=.13+.8*s*Math.sin(t*Math.PI);w=.095;dy=.24;d=.095;
            }
            default -> { return null; }
        }
        return opacity<=.02?null:new Cell(x,y,z,w,dy,d,ink,(float)opacity);
    }
    private static double sq(double x) { return x*x; }
    private static double noise(int x){ double v=Math.sin(x*91.713+73.15)*43758.5453;return v-Math.floor(v); }
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static double ease(double v){return 1-sq(1-clamp(v));}
    private static double smooth(double a,double b,double x){double t=clamp((x-a)/(b-a));return t*t*(3-2*t);}
    private static int blend(int a,int b,double t){
        return ((int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t)<<16)
               | ((int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t)<<8)
               | (int)((a&255)*(1-t)+(b&255)*t);
    }
}
