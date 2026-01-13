package Elvis;

import battlecode.common.*;

public class MicroManager {
    static void tryAttackTrap() throws GameActionException {
        if (Robot.nearEnemies.length == 0
                || (Robot.rc.getRawCheese() < 30 && Robot.rc.getGlobalCheese() < 500)
                || Robot.rc.getRoundNum() - Robot.placeTrapTurn <= 1)
            return;

        for (int i=Robot.nearEnemies.length-1; i>=0; i--) {
            RobotInfo info = Robot.nearEnemies[i];

            Direction dir = Robot.rc.getLocation().directionTo(info.location);
            for (int j=7; j>=0; j--) {
                if (Robot.rc.canPlaceRatTrap(info.location.add(dir))) {
                    Robot.rc.placeRatTrap(info.location.add(dir));
                    Robot.placeTrapTurn = Robot.rc.getRoundNum();
                    return;
                }

                dir = dir.rotateRight();
            }
        }
    }
}
