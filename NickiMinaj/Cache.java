package NickiMinaj;

import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;
import battlecode.common.UnitType;

import java.util.Map;

public class Cache {
    static final int MAX_ALLY_CACHE_SIZE = 8;
    static final int MAX_ENEMY_CACHE_SIZE = 8;
    static final int CACHE_CLEAR_DELAY = 5;

    static RobotInfo[] allyCache = new RobotInfo[MAX_ALLY_CACHE_SIZE];
    static RobotInfo[] enemyCache = new RobotInfo[MAX_ENEMY_CACHE_SIZE];

    static int[] allyCacheTurn = new int[MAX_ALLY_CACHE_SIZE];
    static int[] enemyCacheTurn = new int[MAX_ENEMY_CACHE_SIZE];

    static int allyCachePtr = 0, enemyCachePtr = 0;
    static int allyCacheSize = 0, enemyCacheSize = 0;

    static void insertAlly(RobotInfo ri) {
        if (ri == null) return;

        int goodInsert = allyCachePtr;
        for (int i=0; i<MAX_ALLY_CACHE_SIZE; i++) {
            int id = (allyCachePtr+i)%MAX_ALLY_CACHE_SIZE;
            RobotInfo cur = allyCache[id];
            if (cur != null && cur.getID() == ri.getID()) {
                allyCache[id] = ri;
                allyCacheTurn[id] = Robot.rc.getRoundNum();
                return;
            } else if (cur == null) {
                goodInsert = allyCachePtr;
            }
        }

        if (allyCache[goodInsert] == null) allyCacheSize++;
        if (goodInsert == allyCachePtr) {
            allyCache[allyCachePtr] = ri;
            allyCacheTurn[allyCachePtr++] = Robot.rc.getRoundNum();
            allyCachePtr %= MAX_ALLY_CACHE_SIZE;
        } else {
            allyCache[goodInsert] = ri;
            allyCacheTurn[goodInsert] = Robot.rc.getRoundNum();
        }
    }

    static void insertEnemy(RobotInfo ri) {
        if (ri == null) return;

        int goodInsert = enemyCachePtr;
        for (int i=0; i<MAX_ENEMY_CACHE_SIZE; i++) {
            int id = (enemyCachePtr+i)%MAX_ENEMY_CACHE_SIZE;
            RobotInfo cur = enemyCache[id];
            if (cur != null && cur.getID() == ri.getID()) {
                enemyCache[id] = ri;
                enemyCacheTurn[id] = Robot.rc.getRoundNum();
                return;
            } else if (cur == null) {
                goodInsert = enemyCachePtr;
            }
        }

        if (enemyCache[goodInsert] == null) enemyCacheSize++;
        if (goodInsert == enemyCachePtr) {
            enemyCache[enemyCachePtr] = ri;
            enemyCacheTurn[enemyCachePtr++] = Robot.rc.getRoundNum();
            enemyCachePtr %= MAX_ALLY_CACHE_SIZE;
        } else {
            enemyCache[goodInsert] = ri;
            enemyCacheTurn[goodInsert] = Robot.rc.getRoundNum();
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
    }

    static MapLocation closestEnemy() {
        MapLocation best = null;
        UnitType type = null;
        int dist = Constants.INF, localDist;
        int health = Constants.INF;

        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null) {
                if (best == null) {
                    best = enemyCache[i].location;
                    type = enemyCache[i].type;
                    health = enemyCache[i].health;
                    dist = Robot.myDist(best);
                }
                else if (!enemyCache[i].type.equals(type)) {
                    if (type == UnitType.BABY_RAT) {
                        best = enemyCache[i].location;
                        type = enemyCache[i].type;
                        health = enemyCache[i].health;
                        dist = Robot.myDist(best);
                    }
                }
                else if (dist >= (localDist = Robot.myDist(enemyCache[i].location))) {
                    if (dist > localDist || health > enemyCache[i].health) {
                        best = enemyCache[i].location;
                        type = enemyCache[i].type;
                        health = enemyCache[i].health;
                        dist = localDist;
                    }
                }
            }
        }

        return best;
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
        int close = 0;
        for (int i=MAX_ENEMY_CACHE_SIZE-1; i>=0; i--) {
            if (enemyCache[i] != null && Util.distance(enemyCache[i].location, loc) <= 2)
                close++;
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
                close += 5-Util.distance(allyCache[i].location, loc);
        }

        return close;
    }
}
