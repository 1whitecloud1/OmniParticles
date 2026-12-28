// buildFrame() uses seconds in a different time domain from draw-list rows.
float arenaSeconds(float path,float row){
    float origin=row<90.?-66.:row<174.?-60.:row<288.?24.:row<490.?288.:path==2.?443.:445.;
    return (row-origin)*(1./60.);
}
float stageSeconds(float path,float frame){
#ifdef VM_ARENA
    return arenaSeconds(path,frame);
#else
    return frame*(1./30.);
#endif
}
