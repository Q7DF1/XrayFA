"""Isolated file import, JSON composition, clear and automatic startup acceptance."""
import argparse
import json
import os
from pathlib import Path
import shutil
import signal
import socket
import stat
import subprocess
import tempfile
import time


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--cli', type=Path, required=True)
    parser.add_argument('--core', type=Path, required=True)
    args = parser.parse_args()
    os.umask(0o077)
    with tempfile.TemporaryDirectory(prefix='xrayfa-workflow-') as raw:
        root = Path(raw)
        cli, core = root / 'xrayfa', root / 'xray'
        shutil.copy2(args.cli, cli)
        shutil.copy2(args.core, core)
        env = {**os.environ, 'XRAYFA_HOME': str(root / 'profile')}

        def run(*argv, code=0):
            result = subprocess.run([str(cli), *map(str, argv)], env=env,
                                    capture_output=True, text=True, timeout=40)
            assert result.returncode == code, (argv[0], result.returncode)
            return result

        # Both outbounds must survive composition; imported listeners are replaced.
        source = {'outbounds': [{'protocol': 'freedom', 'tag': 'direct'},
                                {'protocol': 'blackhole', 'tag': 'blocked'}],
                  'inbounds': [{'protocol': 'socks', 'port': 12345}]}
        node = root / 'node.json'
        node.write_text(json.dumps(source, indent=2))
        run('run', code=2)  # Empty automatic selection.
        run('run', '1', '--tun', '--tun', code=2)
        run('run', '1', '--tun', 'true', code=2)
        if os.geteuid() != 0:
            run('run', '1', '--tun', code=4)
            run('run', '--tun', code=4)
        run('add', node)
        output = root / 'validated.json'
        run('check', '1', '--output', output)  # Adjacent core, even outside its cwd.
        config = json.loads(output.read_text())
        assert config['outbounds'] == source['outbounds']
        assert len(config['inbounds']) == 1
        assert config['inbounds'][0]['listen'] == '127.0.0.1'
        assert config['inbounds'][0]['port'] == 10808
        with (root / 'runtime.log').open('wb') as log:
            process = subprocess.Popen([str(cli), 'run'], env=env, stdout=log, stderr=log)
            try:
                for _ in range(300):
                    assert process.poll() is None, 'Automatic startup failed'
                    try:
                        with socket.create_connection(('127.0.0.1', 10808), .1):
                            break
                    except OSError:
                        time.sleep(.05)
                else:
                    raise AssertionError('Listener timeout')
            finally:
                if process.poll() is None:
                    process.send_signal(signal.SIGTERM)
                assert process.wait(timeout=10) == 0
        run('add', node)
        run('run', code=2)  # Ambiguous automatic selection.
        run('clear')
        assert run('ls').stdout == ''
        directory = root / 'profile/.local/share/xrayfa'
        backups = list(directory.glob('nodes.json.backup-*'))
        assert len(backups) == 1
        assert stat.S_IMODE(backups[0].stat().st_mode) == 0o600
        assert len(json.loads(backups[0].read_text())['nodes']) == 2
        run('add', node)
        assert json.loads((directory / 'nodes.json').read_text())['nodes'][0]['id'] == 3
        run('clear', 'extra', code=2)

        # Regression: unread stderr pipe backpressure must not stall SOCKS5 supervision or SIGTERM exit.
        noisy_src = root / 'noisy_core.c'
        noisy_bin = root / 'noisy_core'
        noisy_src.write_text(
            '#include <stdio.h>\n'
            '#include <string.h>\n'
            '#include <unistd.h>\n'
            'int main(int argc, char **argv) {\n'
            '  if (argc > 1 && strcmp(argv[1], "run") == 0 && argc > 2 && strcmp(argv[2], "-test") == 0) return 0;\n'
            '  char buf[512]; memset(buf, \'A\', sizeof(buf) - 2); buf[sizeof(buf) - 2] = \'\\n\'; buf[sizeof(buf) - 1] = 0;\n'
            '  for (;;) { fputs(buf, stderr); fflush(stderr); usleep(1000); }\n'
            '}\n'
        )
        subprocess.run(['cc', '-O2', str(noisy_src), '-o', str(noisy_bin)], check=True)
        os.chmod(noisy_bin, 0o700)
        with socket.socket() as sock:
            sock.bind(('127.0.0.1', 0))
            noisy_port = sock.getsockname()[1]
        process = subprocess.Popen(
            [str(cli), 'run', '3', '--core', str(noisy_bin), '--port', str(noisy_port), '--log-level', 'debug'],
            env=env,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        )
        try:
            time.sleep(0.5)
            assert process.poll() is None, 'Noisy core process exited unexpectedly'
            process.send_signal(signal.SIGTERM)
            assert process.wait(timeout=5) == 0
            log_text = (root / 'profile/.local/state/xrayfa/logs/xrayfa.log').read_text()
            assert 'LOG_QUEUE_END' in log_text and 'terminal_dropped_total=' in log_text
        finally:
            if process.poll() is None:
                process.kill()
                process.wait(timeout=5)
            process.stdout.close()
            process.stderr.close()

        # Portable mode: without XRAYFA_HOME, user-owned executable directory stores data in <exe_dir>/.xrayfa/.
        portable_dir = root / 'portable'
        portable_dir.mkdir(mode=0o755)
        portable_cli = portable_dir / 'xrayfa'
        shutil.copy2(args.cli, portable_cli)
        portable_env = {k: v for k, v in os.environ.items() if k != 'XRAYFA_HOME'}
        res = subprocess.run([str(portable_cli), 'add', str(node)], env=portable_env,
                             capture_output=True, text=True, timeout=40)
        assert res.returncode == 0, res.stderr
        dot_dir = portable_dir / '.xrayfa'
        nodes_file = dot_dir / 'nodes.json'
        assert dot_dir.is_dir() and stat.S_IMODE(dot_dir.stat().st_mode) == 0o700
        assert nodes_file.is_file() and stat.S_IMODE(nodes_file.stat().st_mode) == 0o600
        assert len(json.loads(nodes_file.read_text())['nodes']) == 1
    print('CLI workflow passed: JSON chains, adjacent core, automatic selection, clear, IDs, portable store, and stderr backpressure')


if __name__ == '__main__':
    main()
