#!/usr/bin/env python3
"""Fetch the three datasets the library is built from."""
import os, subprocess, sys, urllib.request
out=sys.argv[1] if len(sys.argv)>1 else '/tmp/setlist-sources'
os.makedirs(out, exist_ok=True)
def get(url, dest):
    print('fetch', url); urllib.request.urlretrieve(url, dest)
get('https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json',
    os.path.join(out,'fedb','dist','exercises.json') if os.makedirs(os.path.join(out,'fedb','dist'),exist_ok=True) is None else '')
get('https://raw.githubusercontent.com/movekit-dev/exercise-database/main/data/exercises.json',
    os.path.join(out,'mk.json'))
if not os.path.isdir(os.path.join(out,'everkinetic')):
    subprocess.run(['git','clone','--depth','1','https://github.com/everkinetic/data.git',
                    os.path.join(out,'everkinetic')], check=True)
print('sources in', out)
