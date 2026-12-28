package com.whitecloud233.modid.omniparticles.client.render.external;


/** Headless checks against the exact production collector/sampler. The fixture contains a
 * tiny detached "ear" and moving appendage: neither could be produced from a whole-entity AABB. */
public final class ExternalSurfaceCheck {
    private static int checks;
    private static void require(boolean b,String why){if(!b)throw new AssertionError(why);checks++;}
    private static final int WHITE=0xffffffff; // native ABGR
    private static final ExternalSkinCache.Skin SKIN=new ExternalSkinCache.Skin(2,2,
            new int[]{0xff0b1ed2,0xff28a020,0xffe64119,WHITE});
    private static void face(PosedQuads q,float x,float y,float z,float w,float h,float u,float v,int tint){
        for(int[] corner:new int[][]{{0,0},{1,0},{1,1},{0,1}}){
            q.vertex(x+corner[0]*w,y+corner[1]*h,z).uv(u,v)
              .color(tint&255,tint>>>8&255,tint>>>16&255,tint>>>24).endVertex();
        }
    }
    private static void animal(PosedQuads q,float pose){
        q.reset();face(q,-.4f,.2f,-.25f,.8f,.45f,.25f,.25f,WHITE);
        face(q,-.4f,.2f,.25f,.8f,.45f,.75f,.25f,WHITE);
        face(q,-.37f,.68f+pose,-.1f,.135f,.30f,.25f,.75f,0xff80ffff);
    }
    public static void main(String[] args){
        var q=new PosedQuads();var s=new SurfaceGrains.Sampler();var a=new SurfaceGrains();var b=new SurfaceGrains();
        animal(q,0);require(q.good()&&q.faces()==3,"exact submitted faces");
        require(s.fill(q,SKIN,a,true)&&a.count<=SurfaceGrains.MAX&&a.faces==3&&a.distinct==3,"bounded independent colors");
        int ears=0;
        for(int i=0;i<a.count;i++){
            require(a.radius[i]>0,"positive cube radius");
            if(a.y[i]>.65f){
                require(a.color[i]==0x194173,"sample authored ear UV ABGR x vertex tint");
                require(a.x[i]<-.23&&Math.abs(a.z[i]+.1f)<1e-5f,"retain detached ear silhouette");ears++;
            }else require(a.color[i]==0xd21e0b||a.color[i]==0x20a028,"exact unmodified body texel");
        }
        require(ears>0,"thin feature not replaced by a box");
        animal(q,.2f);require(s.fill(q,SKIN,b,true)&&b.poseHash!=a.poseHash&&b.count==a.count,"pose hash, grain count");
        for(int i=0;i<a.count;i++){
            require(a.color[i]==b.color[i]&&Math.abs(a.x[i]-b.x[i])<1e-5,"stable grain identities and texture");
            require(Math.abs(b.y[i]-a.y[i]-(a.y[i]>.65f?.2f:0))<1e-5,"only articulated appendage moves");
        }
        animal(q,0);require(s.fill(q,SKIN,b,true)&&b.poseHash==a.poseHash,"deterministic no prior-actor pose leak");
        var transparent=new ExternalSkinCache.Skin(1,1,new int[]{0});
        require(!s.fill(q,transparent,b,false),"fully transparent skin must keep native");
        var glass=new ExternalSkinCache.Skin(1,1,new int[]{0x807f0088});
        require(!s.fill(q,glass,b,false),"unrepresentable translucent base must keep native");
        var cutout=new ExternalSkinCache.Skin(2,2,new int[]{0,0,WHITE,0});
        require(s.fill(q,cutout,b,true)&&b.count==ears,"transparent hidden body not painted");
        q.reset();require(!q.good(),"empty output");q.vertex(0,0,0).uv(0,0).endVertex();
        require(!q.good(),"incomplete quad");
        animal(q,0);face(q,0,0,0,1,1,2,0,WHITE);require(q.good(),"repeat/clamp belongs to the texture for sane overscan");
        animal(q,0);face(q,0,0,0,1,1,65,0,WHITE);require(!q.good(),"unreasonable UV magnitude");
        animal(q,0);q.vertex(Double.NaN,0,0).uv(0,0).endVertex();require(!q.good(),"nonfinite geometry");
        q.reset();for(int i=0;i<=PosedQuads.MAX_FACES;i++)face(q,0,0,0,1,1,0,0,WHITE);
        require(!q.good(),"overbudget collector cannot hide native model");
        q.reset();for(int i=0;i<PosedQuads.MAX_FACES;i++)face(q,0,0,0,(i%3+1)*.05f,.25f,0,0,WHITE);
        require(q.good()&&s.fill(q,SKIN,b,false)&&b.count<=SurfaceGrains.MAX,"worst-case body is bounded");
        System.out.println("ExternalSurfaceCheck checks="+checks+" originalGrains="+a.count+" earGrains="+ears);
    }
}
