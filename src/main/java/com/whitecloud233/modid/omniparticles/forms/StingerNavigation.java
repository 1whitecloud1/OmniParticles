package com.whitecloud233.modid.omniparticles.forms;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded short 3-D path around real cover; results are rechecked during each step. */
final class StingerNavigation {
    private static final double EDGE = .14;
    private record Node(BlockPos cell, int distance, int order, double cost) implements Comparable<Node> {
        @Override public int compareTo(Node b) {
            int byCost = Double.compare(cost,b.cost);
            return byCost != 0 ? byCost : Integer.compare(order,b.order);
        }
    }

    private StingerNavigation() {}

    static boolean open(ServerPlayer player,Vec3 a,Vec3 b) {
        double distance=a.distanceTo(b);
        int probes=Math.max(1,(int)Math.ceil(distance/.24));
        if(probes>32)return false;
        for(int i=0;i<=probes;i++){
            Vec3 center=a.lerp(b,i/(double)probes);
            if(!FormPhysics.blocksClear(player,new AABB(center,center).inflate(EDGE*.5)))return false;
        }
        return true;
    }

    static ArrayDeque<Vec3> find(ServerPlayer player,Vec3 from,Vec3 goal,boolean mirror) {
        BlockPos origin=BlockPos.containing(from);
        Map<BlockPos,Vec3> points=new HashMap<>();
        Map<BlockPos,BlockPos> parents=new HashMap<>();
        Map<BlockPos,Integer> costs=new HashMap<>();
        var queue=new PriorityQueue<Node>();
        points.put(origin,from);
        costs.put(origin,0);
        queue.add(new Node(origin,0,0,0));
        int serial=0;
        Direction[] order=mirror?new Direction[]{Direction.EAST,Direction.SOUTH,Direction.UP,Direction.WEST,Direction.NORTH,Direction.DOWN}
                :new Direction[]{Direction.WEST,Direction.NORTH,Direction.UP,Direction.EAST,Direction.SOUTH,Direction.DOWN};
        for(int i=0;i<180&&!queue.isEmpty();i++){
            Node row=queue.remove();
            BlockPos at=row.cell;
            if(row.distance!=costs.getOrDefault(at,99))continue;
            Vec3 here=points.get(at);
            if(here.distanceToSqr(goal)<=3 && open(player,here,goal)){
                var route=new ArrayDeque<Vec3>();
                for(BlockPos n=at;!n.equals(origin);n=parents.get(n))route.addFirst(points.get(n));
                return route;
            }
            for(Direction dir:order){
                BlockPos next=at.relative(dir);
                int distance=row.distance+1;
                if(distance>=costs.getOrDefault(next,40))continue;
                Vec3 there=Vec3.atBottomCenterOf(next).add(0,.42,0);
                if(!open(player,here,there))continue;
                points.put(next,there);
                parents.put(next,at);
                costs.put(next,distance);
                queue.add(new Node(next,distance,++serial,distance+there.distanceTo(goal)));
            }
        }
        return new ArrayDeque<>();
    }
}
