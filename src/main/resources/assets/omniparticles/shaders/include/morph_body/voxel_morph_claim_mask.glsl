// Desktop packed form of the authoritative occupied particle IDs. Bit zero is the lowest grain.
bool claimedGrain(float id,float word) { return ((int(word) >> (int(id)%24)) & 1) != 0; }
