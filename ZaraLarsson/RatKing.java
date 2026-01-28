package ZaraLarsson;

import battlecode.common.*;

public class RatKing extends Robot {
    static boolean trueRatKing = false;
    static boolean tryToBuild = false;
    static int ratKingsAlive = 1;
    static int myIndex = 17;
    static int cooldownSpawnTurn = 0;


    public RatKing(RobotController rc) throws GameActionException {
        super(rc);

        if (rc.getRoundNum() <= 5) {
            trueRatKing = true;
            for (int i=13; i<18; i++) {
                rc.writeSharedArray(i, 0x3FF);
            }
        }

        rc.writeSharedArray(18, 0x3FF);
        rc.writeSharedArray(20, rc.readSharedArray(20)+1);
        ratKingsAlive = rc.readSharedArray(20);
        System.out.println("Wrote rat king!");

        for (int i=13; i<18; i++) {
            if (rc.readSharedArray(i) == 0x3FF) {
                myIndex = i;
                break;
            }
        }
    }

    void play() throws GameActionException {
//        System.out.println("Starting slot index: " + currentSlotMapping);
        int bonusSpawn = 0;
        if (Cache.enemyCacheSize > 0 && (
                Cache.allyCacheSize - Cache.enemyCacheSize < 0
                || Cache.enemyCacheSize == Cache.MAX_ENEMY_CACHE_SIZE)
        ) bonusSpawn += 30;

        bonusSpawn += (int)(rc.getGlobalCheese() / 100 * (1 + rc.getGlobalCheese() / 2000.0));

        if (rc.getCurrentRatCost() < 30 + bonusSpawn) {
            trySpawn();
        }

        Direction moveDir;
        if (Cache.enemyCacheSize > 0 || closeCat != null)
            moveDir = Navigation.ratKingDirEval();
        else if ((rc.getRoundNum() / 4) % 4 == 0)
            moveDir = Navigation.ratKingDirEval(); // pass
        else if (TargetManager.towersSeen > 0)
            moveDir = Navigation.navigate(TargetManager.closestRatKingTower(rc.getLocation(), myIndex));
        else
            moveDir = Navigation.navigate(center);

        MovementManager.move(moveDir);
        MicroManager.tryBlockCat(true);

        RobotInfo ri = Cache.closestEnemy();
        MapLocation closestEnemy = ri == null ? null : ri.location;
        if (rc.canAttack(closestEnemy)) rc.attack(closestEnemy);

        if (rc.isActionReady()) {
            nearMapInfo = rc.senseNearbyMapInfos();
            closestCheese = null;
            for (int i=nearMapInfo.length-1; i>=0; i--) {
                if (nearMapInfo[i].getCheeseAmount() > 0) {
                    if (closestCheese == null ||
                            myDist(closestCheese) > myDist(nearMapInfo[i].getMapLocation())) {
                        closestCheese = nearMapInfo[i].getMapLocation();
                    }
                }
            }

            if (closestCheese != null) {
                if (rc.canPickUpCheese(closestCheese))
                    rc.pickUpCheese(closestCheese);
            }
        }

        if (rc.isActionReady()) {
            clearSurroundingDirt();
        }

        if (trueRatKing) {
            if (rc.getRoundNum() > 1200 && ratKingsAlive >= 2) {
                if (tryToBuild) {
                    rc.writeSharedArray(18, 0x3FF);
                    tryToBuild = false;
                }
            } else {
                if (rc.getGlobalCheese() >= 1700 + 500 * ratKingsAlive
                        && rc.getRoundNum() > cooldownSpawnTurn + 50
                        && !tryToBuild && TargetManager.towersSeen > ratKingsAlive) {
                    MapLocation target = TargetManager.getClosestSpawningTower(rc.getLocation());
                    rc.writeSharedArray(18, ((target.x / 2) << 5) | (target.y / 2));
                    tryToBuild = true;
                } else if (tryToBuild && rc.readSharedArray(18) == 0x3FF) {
                    tryToBuild = false;
                } else if (tryToBuild && rc.getRoundNum() % 20 == 0) {
                    MapLocation target = TargetManager.getClosestSpawningTower(rc.getLocation());
                    rc.writeSharedArray(18, ((target.x / 2) << 5) | (target.y / 2));
                }
            }
        }
    }

    void initTurn() throws GameActionException {
        super.initTurn();

        if (RobotPlayer.turnCount > 10)
            updateAlive();

        if (rc.readSharedArray(20) > ratKingsAlive)
            cooldownSpawnTurn = rc.getRoundNum();

        ratKingsAlive = rc.readSharedArray(20);
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(myIndex, Util.encodePosition(rc.getLocation()));

        super.endTurn();

        Comms.readSqueaks();

        if (trueRatKing) {
            Comms.updateSharedMines();
            Comms.updateSharedWalls();
        }

        Comms.endTurn();

        if (trueRatKing && rc.getRoundNum() % 30 == 1)
            ConfidenceSymmetry.sprinkleMines();

        ConfidenceSymmetry.runConfidenceCheck();
        rc.setIndicatorString(ConfidenceSymmetry.confHoriz + " " + ConfidenceSymmetry.confVert + " " + ConfidenceSymmetry.confRot);
    }

    void clearSurroundingDirt() throws GameActionException {
        if (!rc.isActionReady()) return;

        Direction[] dirs = {Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST};
        int dir_ptr = rng.nextInt(0, 4);

        MapLocation loc = rc.getLocation()
                .add(dirs[(dir_ptr+2)%4])
                .add(dirs[(dir_ptr+3)%4])
                .add(dirs[(dir_ptr+3)%4]);

        for (int i=17; i>=0; i--) {
            if (rc.canRemoveDirt(loc)) {
                rc.removeDirt(loc);
                return;
            }

            if (myDist(loc) == 4) dir_ptr = (dir_ptr+1) % 4;
            loc = loc.add(dirs[dir_ptr]);
        }
    }

    void trySpawn() throws GameActionException {
        if (!rc.isActionReady()) return;

        RobotInfo ri = Cache.closestEnemy();
        MapLocation ideal = ri == null ? center : ri.location;

        Direction[] dirs = {Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST};
        int dir_ptr = rng.nextInt(0, 4);

        MapLocation loc = rc.getLocation()
                .add(dirs[(dir_ptr+2)%4])
                .add(dirs[(dir_ptr+3)%4])
                .add(dirs[(dir_ptr+3)%4]);

        MapLocation best = null;
        int bestScore = Constants.INF;

        for (int i=17; i>=0; i--) {
            if (rc.canBuildRat(loc)) {
                int score = loc.distanceSquaredTo(ideal);
                if (score < bestScore) {
                    bestScore = score;
                    best = loc;
                }
            }

            if (myDist(loc) == 4) dir_ptr = (dir_ptr+1) % 4;
            loc = loc.add(dirs[dir_ptr]);
        }

        if (best != null) rc.buildRat(best);
    }

    void updateAlive() throws GameActionException {
        int val = rc.readSharedArray(19);
//        System.out.println(val);

        for (int i=0; i<5; i++) {
            if (rc.readSharedArray(13+i) == 0x3FF || i+13 == myIndex) continue;

            int perceivedTurn = (val >> (i * 2)) & 0x3;
            if (((rc.getRoundNum() % 4) - perceivedTurn + 4) % 4 == 3) {
                System.out.println("Rat king has died");
                rc.writeSharedArray(13+i, 0x3FF);
                rc.writeSharedArray(20, rc.readSharedArray(20)-1);

                if (i == 0) {   // replace original rat king
                    trueRatKing = true;
                    rc.writeSharedArray(myIndex, 0x3FF);
                    myIndex = 13;
                    if (rc.readSharedArray(18) != 0x3FF) tryToBuild = true;
                }
            }
        }

        val &= ~(0x3 << ((myIndex - 13) * 2));
        val |= ((rc.getRoundNum() % 4) << ((myIndex - 13) * 2));
//        System.out.println("MASK: " + ((0x3 << ((myIndex - 13) * 2))));
//        System.out.println("ROUND: " + ((rc.getRoundNum() % 4) << ((myIndex - 13) * 2)));

        rc.writeSharedArray(19, val);
    }
}