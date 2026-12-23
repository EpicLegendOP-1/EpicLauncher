"""Pictures of the Epic Client mod list inside a world."""
exec(open('.android-test/game.py').read())
touch(1200, 510); shot('mod-list'); time.sleep(5); shot('mod-list')
sh('input touchscreen swipe 1200 800 1200 400 400'); time.sleep(5); shot('mod-list-down')
