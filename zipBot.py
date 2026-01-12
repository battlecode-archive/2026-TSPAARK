import shutil
import sys
import os

if len(sys.argv) != 2:
    print('Supply a bot package name (and nothing else!)')
    exit(1)

os.chdir(os.path.dirname(__file__))
bot_name = sys.argv[1]
shutil.make_archive(bot_name, 'zip', 'src', bot_name)
print(f"Made {bot_name}.zip")
