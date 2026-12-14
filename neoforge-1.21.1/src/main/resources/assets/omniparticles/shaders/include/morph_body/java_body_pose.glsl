// Only live player bodies opt in. Keep g.rest unchanged for skin UVs, masks,
// colours and donor IDs. The VFX pipeline runs on the posed lattice, not a
// second moving proxy; flight, landing, spills and claim masks still run last.
uniform vec3 BodyJoints; // head, upper body, legs
uniform mat4 BodyHeadPose, BodyTorsoPose, BodyArmPoseL, BodyArmPoseR, BodyLegPoseL, BodyLegPoseR;

bool javaJointActive(float part) {
    return (part<.5 ? BodyJoints.x : part<3.5 ? BodyJoints.y : BodyJoints.z)>.5;
}
mat4 javaJoint(float part) {
    if(part<.5) return BodyHeadPose;
    if(part<1.5) return BodyTorsoPose;
    if(part<2.5) return BodyArmPoseL;
    if(part<3.5) return BodyArmPoseR;
    if(part<4.5) return BodyLegPoseL;
    return BodyLegPoseR;
}
void javaPoseCell(inout Grain cell, inout Motion gait) {
    // setupAnim already includes the walking swing. Never add humanPose's
    // procedural stride a second time on those same joints.
    gait.stride=0.;
    cell.rest=(javaJoint(cell.part)*vec4(cell.rest,1.)).xyz;
}
