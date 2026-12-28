// The quarter second in which the picture is printed instead of lit. Two plates per route:
// the first stands for four frames, the second for the rest. phase runs from 0 to 1.
vec3 impactPrint(vec2 st,vec2 centre,float phase,float route,float exposure,vec3 bloom){
    float aspect=res.x/res.y,first=1.-step(.27,phase);
    // The paper is pushed a little closer while it is on screen.
    st=centre+(st-centre)*(1.-.035*phase);
    vec2 px=1./res,t=1.4*px;
    vec4 tag=lookAt(Sampler1,st);
    vec3 c=glance(st,exposure,bloom,film(bloom));
    vec2 g=vec2(luma(glance(st+vec2(t.x,0.),exposure,vec3(0.),vec3(0.))-glance(st-vec2(t.x,0.),exposure,vec3(0.),vec3(0.))),
                luma(glance(st+vec2(0.,t.y),exposure,vec3(0.),vec3(0.))-glance(st-vec2(0.,t.y),exposure,vec3(0.),vec3(0.))));
    float mine=ours(tag),hero=step(tag.a*255.,29.5),l=luma(c),z=farAt(st),sky=step(.995,z)*(1.-mine);
    vec2 e=vec2(farAt(st+vec2(px.x*1.6,0.))-farAt(st-vec2(px.x*1.6,0.)),farAt(st+vec2(0.,px.y*1.6))-farAt(st-vec2(0.,px.y*1.6)));
    float edge=sat(length(g)*2.2+length(e)*46.);
    vec2 p=(st-centre)*vec2(aspect,1.);
    float grain=h21(floor(st*res*.5));
    if(route<4.5){
        // 创元构界: gold leaf and black ink. Whatever is gold in the work stays leaf, the kingfisher
        // panels take the ink. The first plate has a leaf ground, the second an ink ground.
        vec3 ink=vec3(.0045,.0060,.0056),leaf=vec3(.80,.47,.13)*(.86+.14*grain),jade=vec3(.012,.085,.092);
        float m=max(abs(p.x),abs(p.y)),lines=step(.70,h11(floor(m*52.)+3.))*smoothstep(.16,.62,m);
        float body=smoothstep(.055,.13,l)*smoothstep(-.10,.16,(c.r-c.b)/max(.02,max(c.r,c.b)));
        float ground=first>.5?1.-.86*lines*sky-.80*(1.-sky)*step(.42,fract(st.y*res.y/9.)+z*1.6)*step(z,.55)
                             :lines*sky*.9+(1.-sky)*edge*.55;
        vec3 x=mix(ink,leaf,sat(mix(ground,body,mine)));
        return mix(x,jade,mine*(1.-body)*smoothstep(.03,.12,l)*(1.-.75*first));
    }
    if(route<5.5){
        // 溟胞增殖: a slide under the microscope. The flower is the cell, the player its nucleus:
        // the only thing on the slide that takes the apricot stain.
        vec3 deep=vec3(.0010,.0075,.0068),mint=vec3(.52,.92,.70),stainWarm=vec3(1.,.40,.17);
        vec2 f=(st-.5)*vec2(aspect,1.);
        float field=length(f),round=1.-smoothstep(.470,.474,field),effect=mine*(1.-hero);
        vec3 lit=deep+mix(vec3(.004,.30,.20),vec3(.42,1.,.66),smoothstep(.10,.75,c.g))*smoothstep(.02,.45,c.g)*effect*1.15
                 +stainWarm*smoothstep(.05,.30,c.r-c.g*.55)*effect+mint*edge*.20*(1.-mine);
        vec3 plate=mix(mint*(1.-.16*field),deep,effect*smoothstep(.02,.24,l)+(1.-mine)*edge*.40);
        vec3 body=mix(stainWarm*(.72+.28*smoothstep(.0,.25,l)),deep,smoothstep(.10,.55,length(g)*3.)*.55);
        vec3 x=mix(mix(lit,plate,first),body,hero);
        // Scale bar and the ring of the eyepiece.
        float bar=step(abs(f.x-.27),.055)*step(abs(f.y+.335),.0035)+step(abs(abs(f.x-.27)-.055),.0018)*step(abs(f.y+.335),.011);
        x=mix(x,first>.5?deep:mint,sat(bar));
        return mix(deep*.25,x,round)+mint*.35*(1.-smoothstep(.0,.0022,abs(field-.472)));
    }
    // 全息离散: two inks with Newton's rings for a screen.
    vec3 ink=vec3(.0045,.0075,.0135),pearl=vec3(.88,.76,.62);
    float q2=dot(p,p),fine=smoothstep(.25,.75,.5+.5*cos(q2*62.));
    vec3 ground=mix(pearl*mix(vec3(1.),nacre(q2*1.5)*1.15,.45),pearl*.70,fine*.75);
    float land=(1.-sky)*(1.-mine);
    vec3 a=mix(mix(ground,ground*.74,land*step(.5,fract(st.y*res.y/7.))),ink,sat(mine*(1.-smoothstep(.20,.72,l))+land*edge*.7));
    vec3 b=mix(ink,nacre(q2*1.5+.3)*.95,fine*exp(-q2*1.1)*.8*(1.-mine)+mine*smoothstep(.06,.5,l)+land*edge*.25);
    return mix(b,a,first);
}
