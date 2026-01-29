package ZaraLarsson;

import battlecode.common.*;

/**
 * Movement manager. This class stores info about adjacent tiles. There are three possible cases: PASSAABLE, IMPASSABLE, or FILL+PASSABLE.
 * When bugnaving, Fill+Passable is treated as passable if there are enough resources (this class also has its custom "move" method, which attempts to fill if necessary).
 */
public class MovementManager {

    static final int PASSABLE = 0;
    static final int FILL_PASSABLE = 1;
    static final int IMPASSABLE = 2;

    static final int DIRT = 3;

    static int[] movementTypes;


    static void update() throws GameActionException {
        movementTypes = new int[9];
        for (Direction dir : Robot.directions){
            MapLocation newLoc = Robot.rc.getLocation().add(dir);
            if (!Robot.rc.canSenseLocation(newLoc) && Robot.rc.onTheMap(newLoc)) {
                movementTypes[dir.ordinal()] = (Robot.directTiles[newLoc.x][newLoc.y] >= 0 ? PASSABLE : IMPASSABLE);
            }
            else if (Robot.rc.canMove(dir)) movementTypes[dir.ordinal()] = PASSABLE;
            else {
                if (!Robot.rc.onTheMap(newLoc)){
                    movementTypes[dir.ordinal()] = IMPASSABLE;
                    continue;
                }

                if (!Robot.rc.canRemoveDirt(newLoc)){
                    movementTypes[dir.ordinal()] = IMPASSABLE;
                    continue;
                }
                RobotInfo r = Robot.rc.senseRobotAtLocation(newLoc);
                if (r == null) movementTypes[dir.ordinal()] = FILL_PASSABLE;
                else movementTypes[dir.ordinal()] = IMPASSABLE;
            }
        }
        movementTypes[Direction.CENTER.ordinal()] = 0;
    }

    static boolean canMove(Direction dir){
        return movementTypes[dir.ordinal()] != IMPASSABLE;
    }

    static void move(Direction dir) throws GameActionException {
        if (dir == null || dir == Direction.CENTER) return;
        int m = movementTypes[dir.ordinal()];
        if (m == PASSABLE) {
            if (Robot.rc.canTurn(dir) && !Robot.rc.getDirection().equals(dir))
                Robot.rc.turn(dir);

            RobotInfo[] ri = Robot.rc.senseNearbyRobots(-1, Robot.rc.getTeam().opponent());
            if (ri.length != 0) {
                TargetManager.curObjective = TargetManager.Objective.ATTACK_RAT;
                for (int i=ri.length-1; i>=0; i--) {
                    if (ri[i].team.equals(Robot.rc.getTeam())) {
                        Cache.insertAlly(ri[i]);
                    }
                }
                return;
            }

            if (Robot.rc.canMove(dir)) Robot.rc.move(dir);
            //maybe update
        }
        else if (m == FILL_PASSABLE){
            if (!Robot.rc.canRemoveDirt(Robot.rc.getLocation().add(dir))){
                Robot.rc.setIndicatorDot(Robot.rc.getLocation().add(dir), 255, 0, 0);
                return;
            }

            if (Robot.rc.canTurn(dir) && !Robot.rc.getDirection().equals(dir))
                Robot.rc.turn(dir);
            Robot.rc.removeDirt(Robot.rc.getLocation().add(dir));
            //Robot.rc.move(dir);
        }
    }
}
