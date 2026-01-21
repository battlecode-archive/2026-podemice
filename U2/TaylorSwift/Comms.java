package U2.TaylorSwift;

import battlecode.common.*;

public class Comms {
    static RobotController rc;
    static int tryX = 0;
    static int indMaxWidth, totalNumSlots, modBase, currentSlotMapping;
    static Message[] squeaks;

    static int[] mines;
    static int[] mineOrder = {0, 1, 2, 3, 4, 5, 6, 7};
    static int dirtyRatKingsMines = 0;

    static void init(RobotController rc) {
        Comms.rc = rc;

        mines = new int[8];
        indMaxWidth = Math.ceilDiv(rc.getMapWidth(), 2);
        totalNumSlots = ((rc.getMapWidth()+1)/2) * ((rc.getMapHeight()+1)/2);
        modBase = Math.ceilDiv(
                totalNumSlots,
                10
        ) * 10;
        currentSlotMapping = ((20 * (rc.getRoundNum() - 1)) % modBase);
    }

    static void endTurn() {
        currentSlotMapping = ((20 * (rc.getRoundNum() - 1)) % modBase);
    }

    static int constructSqueak() throws GameActionException {
//        if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT) {
//            int id = Cache.randomEnemy();
//            if (id == -1) return ~0;
//            return constructEnemySqueak(Cache.enemyCache[id], Cache.enemyCacheTurn[id]);
//        }

        int msg = 0;
        int slots_filled = 0;
        if (rc.getRoundNum() % 2 == 0 && TargetManager.towersSeen > 0){
            msg |= (4 << 27);

            MapLocation a = TargetManager.nextRotatingCheeseTower();
            msg |= (a.x << 18) + (a.y << 12);
            slots_filled++;
        }
        if (rc.getRoundNum() % 2 == 0 && TargetManager.towersSeen >= 2){
            msg |= (4 << 24);
            MapLocation a = TargetManager.nextRotatingCheeseTower();
            msg |= (a.x << 6) + a.y;
            slots_filled++;
//            System.out.println(msg);
        }
        if (rc.getRoundNum() % 2 == 0 && slots_filled < 2 && Robot.closeCat != null) {
            msg += (3 << (27 - (3 * slots_filled)));
            MapLocation a = Robot.closeCat.getLocation();
            msg |= (a.x << (18 - (12*slots_filled))) + (a.y << (12 - (12*slots_filled)));
            slots_filled++;
        }

        if (slots_filled == 0){
            int indx = -1;
            int indy = -1;
            boolean assigned = false;
            int reps = 0;

            // randomly select a wall, try 20 times otherwise give up ig
            while(!assigned && reps < 10){
                indx = (tryX = (tryX + 1) % rc.getMapWidth());
                indy = Robot.rng.nextInt(0, rc.getMapHeight());

                assigned = (Robot.directTiles[indx][indy] != 0);
                reps++;
            }

            if(!assigned) {
                // giving up
                return ~0;
            }

            Robot.getLineOriginatingFrom(new MapLocation(indx, indy));
            if (Robot.linePoint1 == null || Robot.linePoint2 == null) return msg;

            msg |= (0b01 << 30);
            if (Robot.directTiles[indx][indy] == 1) msg |= (0b1 << 29);
            msg |= (Robot.linePoint1.x << 18) + (Robot.linePoint1.y << 12) + (Robot.linePoint2.x << 6) + (Robot.linePoint2.y);
        }

        return msg;
    }

    static int constructEnemySqueak(RobotInfo robot, int turnSensed) {
        if (robot == null) return ~0;

        int msg = 0x80000000;
        msg |= robot.location.x << 24;
        msg |= robot.location.y << 18;
        msg |= ((robot.ID - 10000) & 0xFFF) << 6;
        msg |= Util.dirToInt(robot.direction) << 3;
        msg |= (Robot.rc.getRoundNum() - turnSensed) & 0x7;

        return msg;
    }

    static RobotInfo readEnemySqueak(int msg) {
        return new RobotInfo(
                10000 + ((msg >> 6) & 0xFFF),
                rc.getTeam().opponent(),
                UnitType.BABY_RAT,
                100,
                new MapLocation((msg >> 24) & 0x3F, (msg >> 18) & 0x3F),
                Util.intToDir((msg >> 3) & 0x7),
                0,
                0,
                null
        );
    }

    static int[] toCheckWalls = new int[20];
    static void checkSharedUpdates(boolean bypass) throws GameActionException {
        // check walls
        int firstDirty = rc.readSharedArray(42);
        int secondDirty = rc.readSharedArray(43);

        if (bypass) {
            firstDirty = 1023;
            secondDirty = 1023;
        }

        int updateCount = 0;

        if (firstDirty > 0 || secondDirty > 0) {
            for (int i = 0; i < 10; i++) {
                if ((firstDirty & (1 << i)) != 0) {
                    toCheckWalls[updateCount] = 9-i;
                    updateCount++;
                }
                if ((secondDirty & (1 << i)) != 0) {
                    toCheckWalls[updateCount] = 10 + 9-i;
                    updateCount++;
                }
            }
        }

        int nextLocs;
        int idx;
        while (updateCount > 0) {
            nextLocs = rc.readSharedArray(44 + toCheckWalls[updateCount - 1]);
            idx = ((currentSlotMapping + toCheckWalls[updateCount - 1] * 10) % modBase);
            for (int i = 0; i < 10 && idx + i < totalNumSlots; i++) {
                int x = indexToX(idx + i), y = indexToY(idx + i);
                if (Robot.selfKnownIndirect[x][y]) continue;

                int val = (nextLocs & (1 << i)) != 0 ? -1 : 1;
                Robot.indirectTiles[x][y] = val;
                Navigation.BellmanFordNavigator.setPassableBlur(new MapLocation(x*2, y*2), val);
            }
            updateCount--;
        }

        // check mines (and rat kings technically but we always do that right now)
        int newMine = 0;
        boolean found = false;
        int mineDirty = rc.readSharedArray(1);

        if (bypass) {
            mineDirty = 1023;
        }

        if (mineDirty > 0) {
            for (int i = 0; i < 8; i++) {
                if (((mineDirty & (4 << i)) >> (2 + i)) == 1) {
                    newMine = rc.readSharedArray(4 + i);
                    if (newMine == 0) continue;

                    MapLocation newMineLoc = new MapLocation((newMine >> 5) * 2, (newMine & 0x1F) * 2);
                    TargetManager.recordCheeseTower(newMineLoc);
                }
            }
        }

//        TargetManager.displayCheeseTowers();
    }

    static void readSqueaks() throws GameActionException {
        squeaks = rc.readSqueaks(Robot.rc.getRoundNum() - 1);

        for (int i = 0; i < squeaks.length && Clock.getBytecodesLeft() >= 2000; i++) {
            int sqk = squeaks[i].getBytes();
            if (sqk == ~0) continue;

            Cache.insertAlly(new RobotInfo(
               squeaks[i].getSenderID(),
               rc.getTeam(),
               UnitType.BABY_RAT,
               rc.getHealth(),
               squeaks[i].getSource(),
               Direction.CENTER,
               0,
               0,
               null
            ), squeaks[i].getRound());

            if ((sqk >> 30) == 1) {
                boolean isWall = (sqk & (1 << 29)) == 0;
                updateKnownWallLine((sqk >> 12) & 0xFFF, sqk & 0xFFF, isWall);
            } else if ((sqk >> 30) == 0) {
                switch ((sqk >> 27) & 7) {
                    case 4:
                        updateKnownMines((sqk >> 12) & 0xFFF);
                        break;
                    default:
                        break;
                }
                switch ((sqk >> 24) & 7) {
                    case 4:
                        updateKnownMines(sqk & 0xFFF);
                        break;
                    default:
                        break;
                }
            } else if ((sqk & 0xC0000000) == 0x80000000) {
//                RobotInfo ri = readEnemySqueak(sqk);
//                if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT)
//                    Cache.insertEnemy(ri, squeaks[i].getRound() - (sqk & 0x7));
            }
        }
    }

    static void updateKnownMines(int location) throws GameActionException {
        int newLoc = ((location >> 7) << 5) | ((location & 0x3E) >> 1);
        int length = 0;

        MapLocation ml = new MapLocation(location >> 6, location & 0x3F);
        TargetManager.recordCheeseTower(ml);
        if (rc.getType() != UnitType.RAT_KING) return;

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

    static void updateSharedMines() throws GameActionException {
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

    static void updateKnownWall(int x, int y, boolean isWall) throws GameActionException {
        int expected = isWall ? -1 : 1;
        if (Robot.directTiles[x][y] == expected) {
            return;
        }

        Robot.directTiles[x][y] = expected;
        Robot.indirectTiles[x / 2][y / 2] += expected;
        Navigation.BellmanFordNavigator.setPassable(new MapLocation(x, y), !isWall);

        if (rc.getType() != UnitType.RAT_KING) return;

        int idx = locationToIndex(x, y);
        int mask = 1 << (idx % 10);

        Robot.quickDirty[idx / 10] = true;
        Robot.quickGlobalBitmasks[idx / 10] &= ~mask;
        if (Robot.indirectTiles[x / 2][y / 2] <= 0) Robot.quickGlobalBitmasks[idx / 10] |= mask;
    }

    static void updateKnownWallLine(int wallStart, int wallEnd, boolean isWall) throws GameActionException {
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

    static void updateSharedWalls() throws GameActionException {
        int dirty = 0;

        boolean[] quickDirty = Robot.quickDirty;
        int[] quickGlobalBitmasks = Robot.quickGlobalBitmasks;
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

    MapLocation indexToLocation(int index) {
        return new MapLocation(index % indMaxWidth * 2, index / indMaxWidth * 2);
    }

    static int indexToX(int index) {
        return index % indMaxWidth;
    }

    static int indexToY(int index) {
        return index / indMaxWidth;
    }

    static int locationToIndex(MapLocation loc) {
        return loc.x / 2 + loc.y / 2 * indMaxWidth;
    }

    static int locationToIndex(int x, int y) {
        return x / 2 + y / 2 * indMaxWidth;
    }
}
