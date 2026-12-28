package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.elements.Surplus;
import java.util.List;
import net.minecraft.world.phys.Vec3;

public final class ResearchCheck {
    private static final Vec3 NORTH = new Vec3(0,0,-1), EAST = new Vec3(1,0,0);
    private static int checks;
    private static void check(boolean condition, String name) {
        checks++;
        if (!condition) throw new AssertionError(name);
    }
    private static Experiments.Fact fact(String event, String object, String technique, Vec3 direction, boolean training) {
        return new Experiments.Fact(event,object,technique,direction,direction,training);
    }
    private static Experiments.Fact fact(String event) { return fact(event,"one","claw",NORTH,false); }
    public static void main(String[] args) {
        check(StudyPath.IDS.equals(List.of("arms","motion","law","craft","bio","echo")),"stable order");
        int[][] prices={{20,272},{20,0},{20,272},{12,576},{16,272},{20,576}};
        for (var path : StudyPath.values()) {
            int[] price=prices[path.ordinal()];
            check(path.mass()==price[0] && path.surplus()==price[1],"awakening fee "+path);
            for(int rank=0;rank<5;rank++) {
                var run=new Experiments(); var course=path.course(rank);
                check(!course.isEmpty(),path+" course "+rank);
                if (rank>=3) {
                    check(!run.accept(path,rank,false,fact(course.get(0)),1),"off-path tier");
                    check(run.progress(path,rank,2).step()==0,"no hidden partial credit");
                }
                for(int i=0;i<course.size();i++) {
                    boolean alternate = path==StudyPath.ARMS && rank==3 && i==2 || path==StudyPath.BIO && i==course.size()-1
                            || path==StudyPath.LAW && rank==3 && i==2;
                    var proof=fact(course.get(i),"one",alternate?"wings":"claw",alternate?EAST:NORTH,false);
                    check(run.accept(path,rank,true,proof,10+i)==(i+1==course.size()),path+" tier "+rank+" action "+i);
                }
                check(run.progress(path,rank,20).step()==0,"retire evidence");
            }
            check(path.course(5).isEmpty(),"tier cap");
        }
        var run=new Experiments();
        var arms=StudyPath.ARMS;
        check(!run.accept(arms,2,true,fact("counter"),4),"wrong first step");
        run.accept(arms,2,true,fact("guard"),5);
        check(run.progress(arms,2,6).until()==85,"4 s counter window");
        check(!run.accept(arms,2,true,fact("counter","one","claw",NORTH,true),20),"mixed training and real");
        check(!run.accept(arms,2,true,fact("counter"),85),"exclusive deadline");
        run.accept(arms,3,true,fact("peel"),90);
        run.accept(arms,3,true,fact("weapon"),91);
        check(!run.accept(arms,3,true,fact("weapon","two","wings",NORTH,false),92),"same direction");
        check(!run.accept(arms,3,true,fact("weapon","two","claw",EAST,false),93),"same weapon");
        check(run.accept(arms,3,true,fact("weapon","two","wings",EAST,false),94),"flank with different weapon");
        run.accept(StudyPath.ECHO,4,true,fact("relay_node"),100);
        run.accept(StudyPath.ECHO,4,true,fact("migrated","two","",NORTH,false),101);
        check(!run.accept(StudyPath.ECHO,4,true,fact("reclaimed"),102),"cannot combine independent leases");
        run.accept(StudyPath.BIO,1,true,fact("animal"),110);
        check(!run.accept(StudyPath.BIO,1,true,fact("animal"),111),"different traits required");
        run.accept(StudyPath.CRAFT,0,true,fact("stored"),112);
        check(!run.accept(StudyPath.CRAFT,0,true,fact("withdrawn","two","",NORTH,false),113),"same item required");
        run.accept(StudyPath.LAW,3,true,fact("incident"),120);
        run.accept(StudyPath.LAW,3,true,fact("received"),121);
        check(!run.accept(StudyPath.LAW,3,true,fact("slide","","",EAST.scale(12),false),122),"water line too far");
        check(run.progress(StudyPath.LAW,3,124).until()==1320,"original deadline not extended");
        var balance=new Surplus(300,42);
        check(!balance.spend(-1) && !balance.spend(301) && balance.balance()==300,"reject invalid payment atomically");
        check(balance.spend(272) && balance.balance()==28 && balance.stage()==0 && balance.idle()==42,"exact payment and stage");
        check(StudyWords.shortcut("!vm") && !StudyWords.shortcut("!vmx"),"private chat prefix");
        check(StudyWords.encode("路线 武装").equals("main/arms"),"localized aliases");
        check(StudyWords.encode("slot 1 entity|minecraft:chicken|0").equals("slot/1/entity|minecraft:chicken|0"),"preparation identifier");
        check(StudyWords.encode("a b c d e").equals("help"),"bounded tokens");
        System.out.println("ResearchCheck passed: "+checks+" assertions, all 30 courses");
    }
}
