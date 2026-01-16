package LadyGaga;

import battlecode.common.*;

public class RatKing extends Robot {
    int[] mines;
    int filledMines = 0;
    int[] mineOrder = {0, 1, 2, 3, 4, 5, 6, 7};
    int dirtyRatKingsMines;
    int[] updateIndices;
    int updateCounts;

    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
        mines = new int[8];
        dirtyRatKingsMines = 0;
        updateIndices = new int[480];
        updateCounts = 0;
    }

    void play() throws GameActionException {
        System.out.println("Starting slot index: " + currentSlotMapping);
        int bonusSpawn = 0;
        if (Cache.enemyCacheSize > 0 && (
                Cache.allyCacheSize - Cache.enemyCacheSize < 2
                || Cache.enemyCacheSize == Cache.MAX_ENEMY_CACHE_SIZE)
        ) bonusSpawn += 20;

        if (rc.getGlobalCheese() > 2500) {
            bonusSpawn += rc.getGlobalCheese() / (Math.max(rc.getCurrentRatCost(), 50) - 40);
        }

        if (rc.getCurrentRatCost() < 40 + bonusSpawn) {
            MapLocation closestEnemy = Cache.closestEnemy();
            Direction dir = closestEnemy != null ? rc.getLocation().directionTo(closestEnemy) : rc.getDirection();
            for (int i=7; i>=0; i--) {
                if (rc.canBuildRat(rc.getLocation().add(dir).add(dir))) {
                    rc.buildRat(rc.getLocation().add(dir).add(dir));
                    break;
                }

                dir = dir.rotateRight();
            }
        }

        // debug prints
        /*
        int row = rc.getRoundNum() % rc.getMapHeight();
        for (int j = 0; j < rc.getMapWidth(); j++) {
            if (directTiles[j][row] == -1) {
                rc.setIndicatorDot(new MapLocation(j, row), 255, 0, 0);
            } else if (directTiles[j][row] == 1) {
                rc.setIndicatorDot(new MapLocation(j, row), 0, 0, 255);
            } else {
                rc.setIndicatorDot(new MapLocation(j, row), 0, 255, 0);
            }
        } */
        
        int row = (rc.getRoundNum() % rc.getMapHeight()) / 2;
        for (int i = 0; i < rc.getMapWidth() / 2; ++i) {
            if (indirectTiles[i][row] < -1) {
                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 255, 0, 0);
            } else if (indirectTiles[i][row] == 0) {
                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 0, 0, 255);
            } else if (indirectTiles[i][row] == 1) {
                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 0, 255, 0);
            }
        }

        for (int i = 0; i < mines.length; i++) {
            if (mines[i] != 0)
                rc.setIndicatorDot(new MapLocation((mines[i] >> 5) * 2, (mines[i] & 0x1F) * 2), 255, 0, 255);
        }

        Direction away = ((lastSeenCat == null || rc.getRoundNum() - catTurn > 3) ? center : lastSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Util.addMultipleDir(rc.getLocation(), away, 10));

        if (rc.onTheMap(Util.addMultipleDir(rc.getLocation(), away, 10)))
            rc.setIndicatorDot(Util.addMultipleDir(rc.getLocation(), away, 10), 0, 255, 255);

        MovementManager.move(moveDir);
        MicroManager.tryBlockCat();

        MapLocation closestEnemy = Cache.closestEnemy();
        if (rc.canAttack(closestEnemy)) rc.attack(closestEnemy);

        squeaks = rc.readSqueaks(rc.getRoundNum() - 1);
        int sqk = 0;
        for (int i = 0; i < squeaks.length; i++) {
            sqk = squeaks[i].getBytes();
            if ((sqk >> 30) == 1) {
                // debug prints
                System.out.println("Received Wall Squeak " + sqk);
                int p1 = (sqk >> 12) & 0xFFF;
                int p2 = sqk & 0xFFF;
                System.out.println("From points (" + (p1 >> 6) + "," + (p1 & 0x3F) + ") to (" + (p2 >> 6) + "," + (p2 & 0x3F) + ")");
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

        currentSlotMapping = (20 * (rc.getRoundNum() - 1) % modBase);
    }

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
        System.out.println("Found Wall: " + x + "," + y);
        if (directTiles[x][y] == -1) {
            return;
        }
        directTiles[x][y] = -1;
        indirectTiles[x / 2][y / 2] -= 1;

        if (indirectTiles[x / 2][y / 2] <= -2 /*||
            y == rc.getMapHeight() - rc.getMapHeight() % 2 ||
            x == rc.getMapHeight() - rc.getMapHeight() % 2*/ // bound checking uncomment later
        ) {
            updateIndices[updateCounts] = locationToIndex(x, y);
            updateCounts++;
        }
    }

    void updateKnownWallLine(int wallStart, int wallEnd) throws GameActionException {
        int x1 = wallStart >> 6;
        int y1 = wallStart & 0x3F;
        int x2 = wallEnd >> 6;
        int y2 = wallEnd & 0x3F;

        // System.out.println("About to update known wall line: (" + x1 + "," + y1 + ") to (" + x2 + "," + y2 + ")");

        int tmp = 0;

        if (x1 == x2) {
            if (y1 > y2) {
                tmp = y1;
                y1 = y2;
                y2 = tmp;
                tmp = x1;
                x1 = x2;
                x2 = tmp;
            }
            for (int i = y1; i <= y2; i++) {
                updateKnownWall(x1, i);
            }
        } else if (y1 == y2) {
            if (x1 > x2) {
                tmp = y1;
                y1 = y2;
                y2 = tmp;
                tmp = x1;
                x1 = x2;
                x2 = tmp;
            }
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
            if ((currentSlotMapping + 20 < modBase) ? (mapIndex / 10 >= currentSlotMapping && mapIndex / 10 <= (currentSlotMapping + 20)) : 
                    (mapIndex  / 10 >= currentSlotMapping || mapIndex - 10 <= ((currentSlotMapping + 20) % modBase))) {
                arrIndex = (mapIndex / 10 - currentSlotMapping);
                if (mapIndex / 10 < currentSlotMapping) {
                    arrIndex += modBase;
                }
                if (toWrite[arrIndex] == 0) {
                    toWrite[arrIndex] = rc.readSharedArray(44 + arrIndex);
                }
                toWrite[arrIndex] |= 1 << (mapIndex % 10);
                updateCounts--;
                updateIndices[idx] = updateIndices[updateCounts];
                dirty |= 1 << (arrIndex);
            } else {
                idx++;
            }
        }
        if (dirty > 0) {
            System.out.println("Writing walls to shared array");
            for (int i = 0; i < toWrite.length; ++i) {
                if (toWrite[i] != 0) {
                    rc.writeSharedArray(44 + i, toWrite[i]);
                }
            }
            rc.writeSharedArray(42, dirty & 0x3FF);
            rc.writeSharedArray(43, ((dirty >> 10) & 0x3FF));
        } else {
            rc.writeSharedArray(42, 0);
            rc.writeSharedArray(43, 0);
        }
    }
}