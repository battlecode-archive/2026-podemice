package NickiMinaj;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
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
            Direction dir = closestEnemy != null ? rc.getLocation().directionTo(closestEnemy) : rc.getLocation().directionTo(center);
            if (dir == Direction.CENTER) dir = rc.getDirection();
            for (int i=7; i>=0; i--) {
                if (rc.canBuildRat(rc.getLocation().add(dir).add(dir))) {
                    rc.buildRat(rc.getLocation().add(dir).add(dir));
                    break;
                }

                dir = dir.rotateRight();
            }
        }

        Direction moveDir;
        if (Cache.enemyCacheSize > 0 || Robot.lastSeenCat != null && Robot.catTurn >= rc.getRoundNum() - 3)
            moveDir = Navigation.ratKingDirEval();
        else if ((rc.getRoundNum() / 4) % 10 != 0)
            moveDir = Navigation.ratKingDirEval(); // pass
        else if (TargetManager.towersSeen > 0)
            moveDir = Navigation.navigate(TargetManager.closestCheeseTower(rc.getLocation()));
        else
            moveDir = Navigation.navigate(center);

        MovementManager.move(moveDir);
        MicroManager.tryBlockCat(true);

        MapLocation closestEnemy = Cache.closestEnemy();
        if (rc.canAttack(closestEnemy)) rc.attack(closestEnemy);
    }

    void initTurn() throws GameActionException {
        super.initTurn();
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(2, Util.encodePosition(rc.getLocation()));

        // debug prints
//        int row = rc.getRoundNum() % rc.getMapHeight();
//        for (int j = 0; j < rc.getMapWidth(); j++) {
//            if (directTiles[j][row] == -1) {
//                rc.setIndicatorDot(new MapLocation(j, row), 255, 0, 0);
//            } else if (directTiles[j][row] == 1) {
//                rc.setIndicatorDot(new MapLocation(j, row), 0, 0, 255);
//            } else {
//                rc.setIndicatorDot(new MapLocation(j, row), 0, 255, 0);
//            }
//        }

//        int row = (rc.getRoundNum() % rc.getMapHeight()) / 2;
//        for (int i = 0; i < rc.getMapWidth() / 2; ++i) {
//            if (indirectTiles[i][row] <= -1) {
//                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 255, 0, 0);
//            } else if (indirectTiles[i][row] == 0) {
//                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 0, 255, 0);
//            } else if (indirectTiles[i][row] >= 1) {
//                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 0, 0, 255);
//            }
//        }

        for (int i = 0; i < mines.length; i++) {
            if (mines[i] != 0)
                rc.setIndicatorDot(new MapLocation((mines[i] >> 5) * 2, (mines[i] & 0x1F) * 2), 255, 0, 255);
        }

        super.endTurn();

//        System.out.println("Before reading squeaks: " + Clock.getBytecodesLeft());
        readSqueaks();

//        System.out.println("Before updating shared mines: " + Clock.getBytecodesLeft());
        updateSharedMines();

//        System.out.println("Before updating shared walls: " + Clock.getBytecodesLeft());
        updateSharedWalls();

//        System.out.println("After shared walls: " + Clock.getBytecodesLeft());

        currentSlotMapping = ((20 * (rc.getRoundNum() - 1)) % modBase);
    }

    void readSqueaks() throws GameActionException {
        squeaks = rc.readSqueaks(rc.getRoundNum() - 1);

        for (int i = 0; i < squeaks.length; i++) {
            int sqk = squeaks[i].getBytes();
            if ((sqk >> 30) == 1) {
                // debug prints
                System.out.println("Received Wall Squeak " + sqk);
                boolean isWall = (sqk & (1 << 29)) == 0;
                int p1 = (sqk >> 12) & 0xFFF;
                int p2 = sqk & 0xFFF;
                System.out.println("From points (" + (p1 >> 6) + "," + (p1 & 0x3F) + ") to (" + (p2 >> 6) + "," + (p2 & 0x3F) + ")");
                updateKnownWallLine((sqk >> 12) & 0xFFF, sqk & 0xFFF, isWall);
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
    }

    void updateKnownMines(int location) throws GameActionException {
        // rc.setIndicatorDot(new MapLocation((location >> 6), (location & 0x3F)), 0, 255, 0);

        int newLoc = ((location >> 7) << 5) | ((location & 0x3E) >> 1);
        int length = 0;

        MapLocation ml = new MapLocation(location >> 6, location & 0x3F);
        TargetManager.recordCheeseTower(ml);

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

    void updateKnownWall(int x, int y, boolean isWall) throws GameActionException {
        int expected = isWall ? -1 : 1;
        if (directTiles[x][y] == expected) {
            return;
        }

        directTiles[x][y] = expected;
        indirectTiles[x / 2][y / 2] += expected;

        int idx = locationToIndex(x, y);
        int mask = 1 << (idx % 10);

        quickDirty[idx / 10] = true;
        quickGlobalBitmasks[idx / 10] &= ~mask;
        if (indirectTiles[x / 2][y / 2] <= 0) quickGlobalBitmasks[idx / 10] |= mask;
    }

    void updateKnownWallLine(int wallStart, int wallEnd, boolean isWall) throws GameActionException {
        int x1 = wallStart >> 6;
        int y1 = wallStart & 0x3F;
        int x2 = wallEnd >> 6;
        int y2 = wallEnd & 0x3F;

        // System.out.println("About to update known wall line: (" + x1 + "," + y1 + ") to (" + x2 + "," + y2 + ")");

        Direction dir = new MapLocation(x1, y1).directionTo(new MapLocation(x2, y2));
        while (x1 != x2 || y1 != y2) {
            updateKnownWall(x1, y1, isWall);
            x1 += dir.dx;
            y1 += dir.dy;
        }

        updateKnownWall(x2, y2, isWall);
    }

    // doing 10 extra shared array reads, maybe can store this info to the class if bytecode is an issue
    void updateSharedWalls() throws GameActionException {
        int dirty = 0;

        for (int idx=currentSlotMapping; idx<currentSlotMapping+20*10; idx += 10) {
            int trueMapping = (idx % modBase) / 10;

            dirty <<= 1;
            dirty |= (quickDirty[trueMapping] ? 1 : 0);
            quickDirty[trueMapping] = false;

            // always write to array; there may be new spawns needing to read from it
            rc.writeSharedArray(44+(idx-currentSlotMapping)/10, quickGlobalBitmasks[trueMapping]);
        }

        if (dirty > 0) {
            rc.writeSharedArray(42, ((dirty >> 10) & 0x3FF));
            rc.writeSharedArray(43, dirty & 0x3FF);
        } else {
            rc.writeSharedArray(42, 0);
            rc.writeSharedArray(43, 0);
        }
    }
}