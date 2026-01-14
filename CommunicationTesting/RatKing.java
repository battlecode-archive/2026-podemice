package CommunicationTesting;

import battlecode.common.*;

public class RatKing extends Robot {
    int[] mines;
    int[] mineOrder = {0, 1, 2, 3, 4, 5, 6, 7};
    int dirtyRatKingsMines;
    int[] updateIndices;
    int updateCounts;
    int maxHeight;
    int maxWidth;

    // in theory i think you can receive like 480 updates in a turn if there's 5 turns of squeaks perfectly in 
    // the sqrt16 distance from the rat king but uh idk lol, it's probably better to just set a smaller size
    // and manually resize if needed but later problem
    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
        maxHeight = rc.getMapHeight();
        maxWidth = rc.getMapWidth();
        mines = new int[8];
        dirtyRatKingsMines = 0;
        updateIndices = new int[480];
        updateCounts = 0;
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

        squeaks = rc.readSqueaks(-1);
        int sqk = 0;
        for (int i = 0; i < squeaks.length; i++) {
            sqk = squeaks[i].getBytes();
            switch ((sqk >> 27) & 7) {
                case 4:
                    updateKnownMines((sqk >> 12) & 0xFFF);
                    break;
                case 5:
                    updateKnownWalls((sqk >> 12) & 0xFFF);
                    break;
                default:
                    break;
            }
            switch ((sqk >> 24) & 7) {
                case 4:
                    updateKnownMines(sqk & 0xFFF);
                    break;
                case 5:
                    updateKnownWalls(sqk & 0xFFF);
                    break;
                default:
                    break;
            }
        }        
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(2, encodePosition(rc.getLocation()));
    }

    void updateKnownMines(int location) throws GameActionException {
        int newLoc = (location >> 7) << 5 | location & 0x3E;
        int length = 0;

        while (length < 8) {
            if (mines[length] == newLoc) {
                return;
            };
            length++;
        }
        if (length < 8) {
            mines[length] = newLoc;
            mineOrder[length] = length;
            dirtyRatKingsMines |= 4 << (length - 1);
        } else {
            int save = mineOrder[0];
            for (int i = 0; i < 7; i++) {
                mineOrder[i] = mineOrder[i + 1];
            }
            dirtyRatKingsMines |= 4 << (save);
            mineOrder[7] = save;
            mines[save] = newLoc;
        }
    }

    void updateSharedMines() throws GameActionException {
        if (dirtyRatKingsMines > 0) {
            rc.writeSharedArray(1, dirtyRatKingsMines);
            for (int i = 0; i < 8; i++) {
                if ((dirtyRatKingsMines & (4 << i)) == 1) {
                    rc.writeSharedArray(4 + i, mines[4 + i]);
                }
            }
        } else {
            rc.writeSharedArray(1, 0);
        }
        dirtyRatKingsMines = 0;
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
            if ((highestIndex > lowestIndex) ? (mapIndex >= lowestIndex && mapIndex <= highestIndex) : 
                    (mapIndex >= lowestIndex || mapIndex <= highestIndex)) {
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
        } else {
            rc.writeSharedArray(42, 0);
            rc.writeSharedArray(43, 0);
        }
    }
}
