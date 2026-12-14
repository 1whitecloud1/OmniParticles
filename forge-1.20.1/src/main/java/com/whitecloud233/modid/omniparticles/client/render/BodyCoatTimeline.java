package com.whitecloud233.modid.omniparticles.client.render;

import net.minecraft.util.Mth;

/** Observer-local authoritative requests, not driven by the first visible camera frame. */
final class BodyCoatTimeline {
    record End(String id,int form,int tile,float size,float manual) {
        boolean samePose(End b){return b!=null&&form==b.form&&tile==b.tile&&id.equals(b.id)&&manual==b.manual;}
        End sized(float k){return new End(id,form,tile,k,manual);}
    }
    record Frame(End from,End to,float phase,boolean stance) {
        boolean moving(){return !from.samePose(to);}
    }
    private End from,to,queued;
    private double started,span=1,phaseAtStart=1,direction=1,glideClock;
    private float shown,target;
    void first(End end,double now){settle(end);setScale(end.size,now);}
    void request(End next,double now) {
        advance(now);
        if(from==null)first(next,now);
        else if(from.samePose(to)) {
            if(to.samePose(next)) {from=to=next;target=next.size;}
            else begin(to.sized(shown),next,now);
        } else if(next.samePose(from)||next.samePose(to)) {
            queued=null;
            double d=next.samePose(to)?1:0;
            if(d!=direction){phaseAtStart=phase(now);started=now;direction=d;}
        } else queued=next;
    }
    Frame sample(End live,double now) {
        advance(now);
        if(from==null)first(live,now);
        if(from.samePose(to) && to.samePose(live)) {
            target=live.size;
            double dt=Mth.clamp(now-glideClock,0,.25);
            shown=Math.abs(target-shown)<=.002f?target:(float)(shown+(target-shown)*(1-Math.exp(-7.5*dt)));
            glideClock=now;
            End e=live.sized(shown);
            return new Frame(e,e,1,false);
        }
        return new Frame(from,to,(float)phase(now),stance(from,to));
    }
    Frame apply(End next,double now){request(next,now);return sample(next,now);}
    private void advance(double now) {
        while(from!=null&&!from.samePose(to)) {
            double arrive=started+span*Math.abs(direction-phaseAtStart);
            if(now<arrive)return;
            End at=direction==1?to:from,next=queued;
            settle(at);setScale(at.size,arrive);
            if(next!=null&&!next.samePose(at))begin(at,next,arrive);
        }
    }
    private void setScale(float k,double now){shown=target=k;glideClock=now;}
    private void settle(End end){from=to=end;queued=null;phaseAtStart=direction=1;}
    private void begin(End old,End next,double now) {
        from=old;to=next;queued=null;started=now;phaseAtStart=0;direction=1;setScale(next.size,now);
        span=(stance(old,next)?12.:old.form==next.form?20.:
             old.form==6||next.form==6||old.form==5||next.form==5?27.:old.form==3||next.form==3?30.:26.)/30;
    }
    private double phase(double now){return Mth.clamp(phaseAtStart+(direction==1?1:-1)*Math.max(0,now-started)/span,0,1);}
    private static int family(int tile) {
        return switch(tile){case 0,18 -> 1;case 1,15 -> 2;case 3,7,8,11,17 -> 3;case 4,9,16 -> 4;
            case 5,10,12,13,14,19,20 -> 5;default -> -1;};
    }
    private static boolean stance(End a,End b) {
        return a.form==2&&b.form==2&&a.size==b.size&&a.tile!=b.tile&&family(a.tile)>=0&&family(a.tile)==family(b.tile);
    }
}