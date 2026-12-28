package com.whitecloud233.modid.omniparticles.mimic.client;

import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;

/** The source cargo_grid uses capacity, not the storage's padded inventory size. */
record CargoGrid(int columns, int width, int gap, int top) {
    static CargoGrid of(int capacity) {
        int columns = switch (capacity) {
            case 1 -> 1;
            case 3,6,9 -> 3;
            case 5,15 -> 5;
            case 12 -> 4;
            default -> 9;
        };
        return new CargoGrid(columns,columns==9?32:58,columns==9?2:4,(186-((capacity-1)/columns)*42-38)/2);
    }
    void place(BedrockUiScene scene, String path, int i, int capacity) {
        int row=i/columns, col=i%columns, count=Math.min(columns,capacity-row*columns);
        int left=(320-count*(width+gap)+gap)/2;
        scene.offset(path,left+col*(width+gap),top+row*42);
        scene.size(path,width,38);
        for (String part : new String[]{"default","hover","pressed"}) scene.size(path+"/"+part,width,38);
        int side = width==32 ? 16 : 19;
        scene.offset(path+"/empty",width/2-9,13);
        scene.offset(path+"/item",(width-side)/2-1,26-side);
        scene.size(path+"/item",side,side);
        scene.offset(path+"/count",width-24,18);
        scene.size(path+"/caption",width-5,9);
    }
}
