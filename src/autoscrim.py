import http.client
import json
import sys
from urllib.parse import urlparse, parse_qs

# --- ANSI Color Codes ---
class colors:
    GREEN = '\033[92m'
    YELLOW = '\033[93m'
    RED = '\033[91m'
    BLUE = '\033[94m'
    MAGENTA = '\033[95m'
    CYAN = '\033[96m'
    ENDC = '\033[0m'
    BOLD = '\033[1m'

TEAM_COLORS = [colors.BLUE, colors.MAGENTA, colors.CYAN, colors.YELLOW, colors.GREEN]

# The authorization token. It's better to load this from a config file or environment variable.
AUTH_TOKEN = 'Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJ0b2tlbl90eXBlIjoiYWNjZXNzIiwiZXhwIjoxNzY4NjgyMDE2LCJpYXQiOjE3NjgyNTAwMTYsImp0aSI6Ijk5ODA0ZTU0NzFjYzQ2Y2JhMjE0ZWE1YjA0MzMwMTc2IiwidXNlcl9pZCI6MjUxMX0.dnZ2drsnYWp7LwuQjnauiWUF3oTJ_TCs3vBddwbEu9c'
DEFAULT_MAPS = [
    "trapped", "starvation", "DefaultMedium", "DefaultSmall", "evileye",
    "cheeseguardians", "cheesefarm", "DefaultLarge", "UglySweater", "Fossil"
]
OUR_TEAM_NAME = "TSPAARK"

def get_maps(use_front=False):
    """Fetches the list of maps, sorts them by ID, and returns the first or last 10."""
    try:
        conn = http.client.HTTPSConnection("api.battlecode.org")
        headers = {'Authorization': AUTH_TOKEN}
        conn.request("GET", "/api/episode/bc26/map/", headers=headers)
        res = conn.getresponse()
        if res.status == 200:
            maps_data = json.loads(res.read())
            sorted_maps = sorted(maps_data, key=lambda x: x['id'])
            if use_front:
                map_names = [m['name'] for m in sorted_maps[:10]]
                print(f"Using first {len(map_names)} maps.")
            else:
                map_names = [m['name'] for m in sorted_maps[-10:]]
                print(f"Using latest {len(map_names)} maps.")
            return map_names
        else:
            print(f"{colors.RED}Failed to fetch maps (status: {res.status}), using default map list.{colors.ENDC}")
            return DEFAULT_MAPS
    except Exception as e:
        print(f"{colors.RED}Error fetching maps: {e}, using default map list.{colors.ENDC}")
        return DEFAULT_MAPS
    finally:
        if 'conn' in locals():
            conn.close()

def get_opponents(filter_unranked_accept=True, num_teams_to_fetch=10, skip_teams=0):
    """Fetches opponent objects from the API based on rating, with optional filtering and skipping."""
    opponents = []
    teams_considered = 0
    url = "/api/team/bc26/t/?has_active_submission=true&ordering=-rating%2Cname&page=1&search="
    
    print(f"Fetching up to {num_teams_to_fetch} opponent teams (filtering for unranked acceptance: {filter_unranked_accept}, skipping first {skip_teams})...")

    try:
        conn = http.client.HTTPSConnection("api.battlecode.org")
        headers = {'Authorization': AUTH_TOKEN}

        while url and len(opponents) < num_teams_to_fetch:
            conn.request("GET", url, headers=headers)
            res = conn.getresponse()

            if res.status != 200:
                print(f"{colors.RED}Failed to fetch teams (status: {res.status}) from {url}{colors.ENDC}")
                break

            data = json.loads(res.read())
            
            for team in data.get('results', []):
                if team.get('name') == OUR_TEAM_NAME:
                    continue

                eligible_team = False
                if filter_unranked_accept:
                    if team.get('profile', {}).get('auto_accept_reject_unranked') == 'A':
                        eligible_team = True
                else:
                    eligible_team = True

                if eligible_team:
                    teams_considered += 1
                    if teams_considered <= skip_teams:
                        continue
                    opponents.append(team)

                if len(opponents) >= num_teams_to_fetch:
                    break
            
            next_url = data.get('next')
            if next_url:
                parsed_url = urlparse(next_url)
                url = parsed_url.path + "?" + parsed_url.query
            else:
                url = None

    except Exception as e:
        print(f"{colors.RED}An error occurred while fetching opponents: {e}{colors.ENDC}")
    finally:
        if 'conn' in locals():
            conn.close()

    print(f"Found {len(opponents)} opponent teams.")
    return opponents

def send_request(player_id, map_names, player_order):
    """Sends a scrimmage request and returns True on success, False on failure."""
    try:
        conn = http.client.HTTPSConnection("api.battlecode.org")
        payload = json.dumps({
            "is_ranked": False,
            "requested_to": player_id,
            "player_order": player_order,
            "map_names": map_names
        })
        headers = {
            'Origin': 'https://play.battlecode.org',
            'Priority': 'u=1,i',
            'Referer': 'https://play.battlecode.org',
            'Content-Type': 'application/json',
            'Authorization': AUTH_TOKEN
        }
        conn.request("POST", "/api/compete/bc26/request/", payload, headers)
        res = conn.getresponse()
        if res.status not in [200, 201]:
             print(f"\n{colors.RED}Error response for ID {player_id} (order: {player_order}): {res.status} {res.reason}\n{res.read().decode('utf-8')}{colors.ENDC}")
             return False
        return True
    except Exception as e:
        print(f"{colors.RED}Error sending request for ID {player_id} (order: {player_order}): {e}{colors.ENDC}")
        return False
    finally:
        if 'conn' in locals():
            conn.close()

if __name__ == "__main__":
    filter_unranked_accept = True
    num_teams_to_fetch = 10
    skip_teams = 0
    use_front_maps = False

    args = sys.argv[1:]
    i = 0
    while i < len(args):
        if args[i] == '--force':
            filter_unranked_accept = False
            i += 1
        elif args[i] == '--front':
            use_front_maps = True
            i += 1
        elif args[i] == '--teams':
            if i + 1 < len(args):
                try:
                    num_teams_to_fetch = int(args[i+1])
                    if num_teams_to_fetch <= 0:
                        print(f"{colors.YELLOW}Warning: --teams must be a positive integer. Using default (10).{colors.ENDC}")
                        num_teams_to_fetch = 10
                    i += 2
                except ValueError:
                    print(f"{colors.RED}Error: --teams requires an integer value. Using default (10).{colors.ENDC}")
                    i += 2
            else:
                print(f"{colors.RED}Error: --teams requires a value. Using default (10).{colors.ENDC}")
                i += 1
        elif args[i] == '--skip':
            if i + 1 < len(args):
                try:
                    skip_teams = int(args[i+1])
                    if skip_teams < 0:
                        print(f"{colors.YELLOW}Warning: --skip must be a non-negative integer. Using default (0).{colors.ENDC}")
                        skip_teams = 0
                    i += 2
                except ValueError:
                    print(f"{colors.RED}Error: --skip requires an integer value. Using default (0).{colors.ENDC}")
                    i += 2
            else:
                print(f"{colors.RED}Error: --skip requires a value. Using default (0).{colors.ENDC}")
                i += 1
        else:
            print(f"{colors.YELLOW}Unknown argument: {args[i]}{colors.ENDC}")
            i += 1

    print("--- Battlecode Auto-Scrimmer ---")
    opponents = get_opponents(filter_unranked_accept=filter_unranked_accept, num_teams_to_fetch=num_teams_to_fetch, skip_teams=skip_teams)

    if not opponents:
        print("No opponents found.")
    else:
        latest_maps = get_maps(use_front=use_front_maps)
        map_count = len(latest_maps)
        
        for i, opponent in enumerate(opponents):
            team_name = opponent.get('name', 'Unknown')
            team_id = opponent.get('id')
            unranked_status = opponent.get('profile', {}).get('auto_accept_reject_unranked', 'M')
            
            color = TEAM_COLORS[i % len(TEAM_COLORS)]
            colored_name = f"{color}{colors.BOLD}{team_name}{colors.ENDC}"
            
            # Overall opponent number for display
            opponent_display_num = i + 1 + skip_teams 

            if unranked_status == 'A':
                print(f"\n{colors.BOLD}Team {opponent_display_num}:{colors.ENDC} Running scrims against {colored_name} on {map_count} maps.")
                print(f"  Scrim 1 (Requester First): ", end="")
                send_request(team_id, latest_maps, player_order='+')
                print(f"  Scrim 2 (Requester Last): ", end="")
                send_request(team_id, latest_maps, player_order='-')
            elif unranked_status == 'R':
                print(f"\n{colors.BOLD}Team {opponent_display_num}:{colors.ENDC} Skipped {colored_name} ({colors.RED}Auto-Rejects Unranked{colors.ENDC}).")
            else: # Includes 'M' for Manual, 'P' for pending, etc.
                 # This branch is taken if filter_unranked_accept is False OR unranked_status is not 'A' or 'R'
                print(f"\n{colors.BOLD}Team {opponent_display_num}:{colors.ENDC} Requesting scrims against {colored_name} on {map_count} maps ({colors.YELLOW}Status: {unranked_status} / Manual Accept{colors.ENDC}).")
                print(f"  Scrim 1 (Requester First): ", end="")
                send_request(team_id, latest_maps, player_order='+')
                print(f"  Scrim 2 (Requester Last): ", end="")
                send_request(team_id, latest_maps, player_order='-')