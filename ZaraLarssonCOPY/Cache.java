package ZaraLarssonCOPY;

import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;
import battlecode.common.UnitType;

public class Cache {
    static final int MAX_ALLY_CACHE_SIZE = 12;
    static final int MAX_ENEMY_CACHE_SIZE = 12;
    static final int MAX_CAT_CACHE_SIZE = 2;
    static final int CACHE_CLEAR_DELAY = 3;
    static final int CAT_CACHE_CLEAR_DELAY = 3;

    static RobotInfo[] allyCache = new RobotInfo[MAX_ALLY_CACHE_SIZE];
    static RobotInfo[] enemyCache = new RobotInfo[MAX_ENEMY_CACHE_SIZE];
    static RobotInfo[] catCache = new RobotInfo[MAX_CAT_CACHE_SIZE];

    static int[] allyCacheTurn = new int[MAX_ALLY_CACHE_SIZE];
    static int[] enemyCacheTurn = new int[MAX_ENEMY_CACHE_SIZE];
    static int[] catCacheTurn = new int[MAX_CAT_CACHE_SIZE];

    static int allyCachePtr = 0, enemyCachePtr = 0, catCachePtr = 0;
    static int allyCacheSize = 0, enemyCacheSize = 0, catCacheSize = 0;

    static void insertAlly(RobotInfo ri) {
        insertAlly(ri, Robot.rc.getRoundNum());
    }

    static void insertAlly(RobotInfo ri, int turn) {
        if (ri == null) return;

        int goodInsert = allyCachePtr;
        for (int i=0; i<MAX_ALLY_CACHE_SIZE; i++) {
            int id = (allyCachePtr+i)%MAX_ALLY_CACHE_SIZE;
            RobotInfo cur = allyCache[id];
            if (cur != null && cur.getID() == ri.getID()) {
                allyCache[id] = ri;
                allyCacheTurn[id] = turn;
                return;
            } else if (cur == null) {
                goodInsert = allyCachePtr;
            }
        }

        if (allyCache[goodInsert] == null) allyCacheSize++;
        if (goodInsert == allyCachePtr) {
            allyCache[allyCachePtr] = ri;
            allyCacheTurn[allyCachePtr++] = turn;
            allyCachePtr %= MAX_ALLY_CACHE_SIZE;
        } else {
            allyCache[goodInsert] = ri;
            allyCacheTurn[goodInsert] = turn;
        }
    }

    static void insertEnemy(RobotInfo ri) {
        insertEnemy(ri, Robot.rc.getRoundNum());
    }

    static void insertEnemy(RobotInfo ri, int turn) {
        if (ri == null || Robot.rc.getRoundNum() - turn > CACHE_CLEAR_DELAY) return;

        int goodInsert = enemyCachePtr;
        for (int i=0; i<MAX_ENEMY_CACHE_SIZE; i++) {
            int id = (enemyCachePtr+i)%MAX_ENEMY_CACHE_SIZE;
            RobotInfo cur = enemyCache[id];
            if (cur != null && cur.getID() == ri.getID()) {
                if (turn <= enemyCacheTurn[id]) return;
                enemyCache[id] = ri;
                enemyCacheTurn[id] = turn;
                return;
            } else if (cur == null) {
                goodInsert = enemyCachePtr;
            }
        }

        if (enemyCache[goodInsert] == null) enemyCacheSize++;
        if (goodInsert == enemyCachePtr) {
            enemyCache[enemyCachePtr] = ri;
            enemyCacheTurn[enemyCachePtr++] = turn;
            enemyCachePtr %= MAX_ALLY_CACHE_SIZE;
        } else {
            enemyCache[goodInsert] = ri;
            enemyCacheTurn[goodInsert] = turn;
        }
    }

    static void insertCat(RobotInfo ri) {
        if (ri == null) return;

        int goodInsert = enemyCachePtr;
        for (int i=0; i<MAX_CAT_CACHE_SIZE; i++) {
            RobotInfo cur = catCache[i];
            if (cur != null && cur.getID() == ri.getID()) {
                enemyCache[i] = ri;
                enemyCacheTurn[i] = Robot.rc.getRoundNum();
                return;
            } else if (cur == null) {
                catCache[i] = ri;
                catCacheSize++;
                return;
            }
        }
    }

    static void clearCache() {
        int round = Robot.rc.getRoundNum();

        for (int i=MAX_ALLY_CACHE_SIZE-1; i>=0; i--) {
            if (allyCache[i] != null && (round - allyCacheTurn[i]>CACHE_CLEAR_DELAY
                    || (Robot.rc.canSenseLocation(allyCache[i].location)
                    && !Robot.rc.canSenseRobotAtLocation(allyCache[i].location)))) {
                allyCache[i] = null;
                allyCacheSize--;
            }
        }

        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null && (round - enemyCacheTurn[i] > CACHE_CLEAR_DELAY
                    || (Robot.rc.canSenseLocation(enemyCache[i].location)
                    && !Robot.rc.canSenseRobotAtLocation(enemyCache[i].location)))) {
                enemyCache[i] = null;
                enemyCacheSize--;
            }
        }

        for (int i=MAX_CAT_CACHE_SIZE-1; i>=0; i--) {
            if (catCache[i] != null && (round - catCacheTurn[i] > CAT_CACHE_CLEAR_DELAY
                    || (Robot.rc.canSenseLocation(catCache[i].location)
                    && !Robot.rc.canSenseRobotAtLocation(catCache[i].location)))) {
                catCache[i] = null;
                catCacheSize--;
            }
        }
    }

    static RobotInfo closeCat() {
        if (catCache[0] != null) return catCache[0];
        if (catCache[1] != null) return catCache[1];

        return null;
    }

    static int randomPtr = 0;
    static int randomEnemy() {
        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[(randomPtr+i)%MAX_ENEMY_CACHE_SIZE] != null) {
                randomPtr += i;
                randomPtr %= MAX_ENEMY_CACHE_SIZE;
                return randomPtr++;
            }
        }

        return -1;
    }

    static RobotInfo closestEnemy() {
        return closestEnemy(Robot.rc.getLocation());
    }

    static RobotInfo closestEnemy(MapLocation from) {
        RobotInfo bestInfo = null;
        MapLocation best = null;
        UnitType type = null;
        int dist = Constants.INF, localDist;
        int health = Constants.INF;

        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null) {
                if (best == null) {
                    bestInfo = enemyCache[i];
                    best = enemyCache[i].location;
                    type = enemyCache[i].type;
                    health = enemyCache[i].health;
                    dist = Robot.myDist(best);
                }
                else if (!enemyCache[i].type.equals(type)) {
                    if (type == UnitType.BABY_RAT) {
                        bestInfo = enemyCache[i];
                        best = enemyCache[i].location;
                        type = enemyCache[i].type;
                        health = enemyCache[i].health;
                        dist = Robot.myDist(best);
                    }
                }
                else if (dist >= (localDist = from.distanceSquaredTo(enemyCache[i].location))) {
                    if (enemyCache[i].carryingRobot != null && bestInfo.carryingRobot == null) {
                        bestInfo = enemyCache[i];
                        best = enemyCache[i].location;
                        type = enemyCache[i].type;
                        health = enemyCache[i].health;
                        dist = Robot.myDist(best);
                    }
                    else if (dist > localDist || health > enemyCache[i].health) {
                        bestInfo = enemyCache[i];
                        best = enemyCache[i].location;
                        type = enemyCache[i].type;
                        health = enemyCache[i].health;
                        dist = localDist;
                    }
                }
            }
        }

        return bestInfo;
    }

    static int getNumCloseEnemy(MapLocation loc) {
        int close = 0;
        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null && enemyCache[i].location.distanceSquaredTo(loc) <= 2)
                close++;
        }

        return close;
    }

    static int getNumCloseEnemyKing(MapLocation loc) {
        int close = 0, d;
        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null && (d = Util.distance(enemyCache[i].location, loc)) <= 3)
                close += 4 - d;
        }

        return close;
    }

    static int getNumCloseAlly(MapLocation loc) {
        int close = 0;
        for (int i=MAX_ALLY_CACHE_SIZE-1; i>=0; i--) {
            if (allyCache[i] != null && allyCache[i].location.distanceSquaredTo(loc) <= 3)
                close++;
        }

        return close;
    }

    static int getNumCloseAllyKing(MapLocation loc) {
        int close = 0;
        for (int i=MAX_ALLY_CACHE_SIZE-1; i>=0; i--) {
            if (allyCache[i] != null && Util.distance(allyCache[i].location, loc) <= 4)
                close += 5- Util.distance(allyCache[i].location, loc);
        }

        return close;
    }

    static RobotInfo robotAt(MapLocation loc) {
        for (int i=MAX_ALLY_CACHE_SIZE-1; i>=0; i--) {
            if (allyCache[i] != null && loc.equals(allyCache[i].location))
                return allyCache[i];
        }

        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null && loc.equals(enemyCache[i].location))
                return enemyCache[i];
        }

        for (int i=MAX_CAT_CACHE_SIZE-1; i>=0; i--) {
            if (catCache[i] != null && loc.equals(catCache[i].location))
                return catCache[i];
        }

        return null;
    }

    static void displayCache() throws GameActionException {
        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null)
                Robot.rc.setIndicatorDot(enemyCache[i].location, 255, 0, 0);
        }

        for (int i=MAX_ALLY_CACHE_SIZE-1; i>=0; i--) {
            if (allyCache[i] != null)
                Robot.rc.setIndicatorDot(allyCache[i].location, 0, 255, 0);
        }

        for (int i=MAX_CAT_CACHE_SIZE-1; i>=0; i--) {
            if (catCache[i] != null)
                Robot.rc.setIndicatorDot(catCache[i].location, 0, 0, 255);
        }
    }
}
