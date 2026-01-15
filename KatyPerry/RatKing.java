package KatyPerry;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.RobotController;

public class RatKing extends Robot {
    int[] mines;
    int filledMines = 0;
    int[] mineOrder = {0, 1, 2, 3, 4, 5, 6, 7};
    int dirtyRatKingsMines;
    int[] updateIndices;
    int updateCounts;
    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
    }

    void play() throws GameActionException {
        if (rc.getCurrentRatCost() < 40) {
            Direction dir = rc.getDirection();
            for (int i=7; i>=0; i--) {
                if (rc.canBuildRat(rc.getLocation().add(dir).add(dir))) {
                    rc.buildRat(rc.getLocation().add(dir).add(dir));
                    break;
                }

                dir = dir.rotateRight();
            }
        }

        Direction away = ((lastSeenCat == null || rc.getRoundNum() - catTurn > 3) ? center : lastSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Util.addMultipleDir(rc.getLocation(), away, 10));

        if (rc.onTheMap(Util.addMultipleDir(rc.getLocation(), away, 10)))
            rc.setIndicatorDot(Util.addMultipleDir(rc.getLocation(), away, 10), 0, 255, 255);

        MovementManager.move(moveDir);
        MicroManager.tryBlockCat();

        squeaks = rc.readSqueaks(rc.getRoundNum() - 1);
        int sqk = 0;
        for (int i = 0; i < squeaks.length; i++) {
            sqk = squeaks[i].getBytes();
            if ((sqk >> 30) == 1) {
                updateKnownWallLine((sqk >> 12) & 0xFFF, sqk & 0xFFF);
            } else {
                switch ((sqk >> 27) & 7) {
                    case 4:
                        updateKnownMines((sqk >> 12) & 0xFFF);
                        break;
                    //case 5:
                    //    updateKnownWalls((sqk >> 12) & 0xFFF);
                    //    break;
                    default:
                        break;
                }
                switch ((sqk >> 24) & 7) {
                    case 4:
                        updateKnownMines(sqk & 0xFFF);
                        break;
                    //case 5:
                    //    updateKnownWalls(sqk & 0xFFF);
                    //    break;
                    default:
                        break;
                }   
            }
        }        

        updateSharedMines();
        updateSharedWalls();
    }

    void initTurn() throws GameActionException {
        super.initTurn();
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(2, Util.encodePosition(rc.getLocation()));
    }

    // note: location is in form xxxxxxyyyyyy
    void updateKnownMines(int location) throws GameActionException {
        // rc.setIndicatorDot(new MapLocation((location >> 6), (location & 0x3F)), 0, 255, 0);

        int newLoc = ((location >> 7) << 5) | ((location & 0x3E) >> 1);
        int length = 0;

        // rc.setIndicatorDot(new MapLocation((newLoc >> 5) * 2, (newLoc & 0x1F) * 2), 255, 0, 255);

        while (length < 8) {
            if (mines[length] == newLoc) {
                return;
            }
            if (mines[length] == 0) {
                break;
            }
            length++;
        }
        if (length < 8) {
            mines[length] = newLoc;
            mineOrder[length] = length;
            dirtyRatKingsMines |= 4 << (length);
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
                if (((dirtyRatKingsMines & (4 << i)) >> (2 + i)) == 1) {
                    rc.writeSharedArray(4 + i, mines[i]);
                }
            }
        } else {
            rc.writeSharedArray(1, 0);
        }
        dirtyRatKingsMines = 0;
    }

    void updateKnownWall(int x, int y) throws GameActionException {
        if (directTiles[y][x] == 1) {
            return;
        }
        directTiles[y][x] = 1;
        indirectTiles[y / 2][x / 2] += 1;

        if (y == rc.getMapHeight() || x == rc.getMapWidth() || indirectTiles[y / 2][x / 2] >= 2) {
            updateIndices[updateCounts] = locationToIndex(x, y);
            updateCounts++;
        }
    }

    void updateKnownWallLine(int wallStart, int wallEnd) throws GameActionException {
        int x1 = wallStart >> 6;
        int y1 = wallStart & 0x3F;
        int x2 = wallEnd >> 6;
        int y2 = wallEnd & 0x3F;

        int tmp = 0;
        if (x1 > x2) {
            tmp = x1;
            x1 = x2;
            x2 = tmp;
        }
        if (y1 > y2) {
            tmp = y1;
            y1 = y2;
            y2 = tmp;
        }

        if (x1 == x2) {
            for (int i = y1; i <= y2; i++) {
                updateKnownWall(x1, i);
            }
        } else {
            for (int i = x1; i <= x2; i++) {
                updateKnownWall(i, y1);
            }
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
