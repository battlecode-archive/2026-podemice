package CommunicationTesting;

import battlecode.common.*;

public class RatKing extends Robot {
    int[] mines;
    int[] updateIndices;
    int updateCounts;
    int maxHeight;
    int maxWidth;
    int lowestIndex;
    int highestIndex;
    int modBase;

    // in theory i think you can receive like 480 updates in a turn if there's 5 turns of squeaks perfectly in 
    // the sqrt16 distance from the rat king but uh idk lol, it's probably better to just set a smaller size
    // and manually resize if needed but later problem
    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
        maxHeight = rc.getMapHeight();
        maxWidth = rc.getMapWidth();
        mines = new int[8];
        updateIndices = new int[480];
        updateCounts = 0;
        lowestIndex = 0;
        highestIndex = 199;
        modBase = locationToIndex(rc.getMapWidth() - 1, rc.getMapHeight() - 1);
    }

    void play() throws GameActionException {
        if (rc.canTurn()) {
            rc.turn(RobotPlayer.directions[rng.nextInt(0, 8)]);
        }

        if (rc.getCurrentRatCost() < 30 && rc.canBuildRat(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()))) {
            rc.buildRat(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()));
        }

        Direction away = (lastSeenCat == null || (rc.getRoundNum() - catTurn > 3) ? center : lastSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Navigation.addMultipleDir(rc.getLocation(), away, 10));
        if (rc.canMove(moveDir))
            rc.move(moveDir);
    }

    void initTurn() throws GameActionException {
        super.initTurn();

        lowestIndex = (lowestIndex + 1) % modBase;

    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(0, encodePosition(rc.getLocation()));
    }

    // location should be a 12 bit integer (6 bits x followed by 6 bits y)

    /* 
    this is like, a lot of reads/writes so if we need to save bytecode this is a pretty easy place to cut
    
    i did it this way because i'm not sure if we can locally store each mine location's age (what if >1 rat king)
    
    if we end up with remaining space in the shared array, we can reduce the number of writes from 8 to 4 (i think) by
    using another 3(?) slots to encode the ranking of the 8 cheese mine slots in terms of age

    as a tangent concern, do we think replacing the oldest mine might have some drawbacks? is it LRU time??!?!?
    */
    void cheeseMineUpdateHandler(int location) throws GameActionException {
        int newLoc = (location >> 7) << 5 | location & 0x3E;
        int length = 0;
        for (int i = 4; i <= 11; i++) {
            int nextMine = rc.readSharedArray(i);
            if (nextMine == newLoc) {
                return;
            }
            if (nextMine == 0) {
                break;
            } 
            mines[length] = nextMine;
            length++;
        }

        if (length < 8) {
            rc.writeSharedArray(4 + length, newLoc);
        } else {
            for (int i = 4; i <= 10; i++) {
                rc.writeSharedArray(i, mines[i - 3]);
            }
            rc.writeSharedArray(11, newLoc);
        }
    }

    void updateKnownWalls(int wallLocation) throws GameActionException {
        int x = wallLocation >> 6;
        int y = wallLocation & 0x3F;

        if (directTiles[y][x] == 1) {
            return;
        }
        directTiles[y][x] = 1;
        indirectTiles[y / 2][x / 2] += 1;

        if (y == maxHeight || x == maxWidth || indirectTiles[y / 2][x / 2] >= 2) {
            updateIndices[updateCounts] = locationToIndex(x, y);
            updateCounts++;
        }
    }

    // doing 10 extra shared array reads, maybe can store this info to the class if bytecode is an issue
    void updateSharedWalls() throws GameActionException {
        int[] toWrite = new int[20];
        int dirty = 0;
        int idx = 0;
        int mapIndex;
        int arrIndex;
        while (idx < updateCounts) {
            mapIndex = updateIndices[idx];
            if (mapIndex >= lowestIndex && mapIndex <= highestIndex) {
                arrIndex = (mapIndex - lowestIndex) / 10;
                if (toWrite[arrIndex] == 0) {
                    toWrite[arrIndex] = rc.readSharedArray(44 + arrIndex);
                }
                toWrite[arrIndex] |= 1 << (mapIndex % 10);
                updateCounts--;
                mapIndex = updateIndices[updateCounts];
                dirty |= 1 << (arrIndex);
            } else {
                idx++;
            }
        }
        if (dirty > 0) {
            for (int i = 0; i < toWrite.length; ++i) {
                if (toWrite[i] != 0) {
                    rc.writeSharedArray(44 + i, toWrite[i]);
                }
            }
            rc.writeSharedArray(42, dirty & 0x3FF);
            rc.writeSharedArray(43, (dirty >> 10 & 0x3FF));
        }
    }
}
