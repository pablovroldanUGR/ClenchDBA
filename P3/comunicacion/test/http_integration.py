#!/usr/bin/env python3
"""Servidor HTTP simulado y JADE aislado: no utiliza el laboratorio ni la plataforma local."""
import collections
import json
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

project = Path(__file__).resolve().parents[1]
repo = project.parents[1]
state = {}


class API(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'

    def setup(self):
        super().setup()
        self.connection.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)

    def log_message(self, *_):
        pass

    def reply(self, body=None, code=200):
        if body is None:
            body = {'control': {'runId': 42, 'runStatus': state['status']}}
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if '/challenges/' in self.path:
            agents = [dict(roleCode='PRINCIPAL', agentTypeId=state['principal'], isDefault=True,
                           sensorCodes=['grid.position', 'grid.bumpers', 'grid.target', 'grid.energy'],
                           actionCodes=['grid.move.' + d for d in ['north', 'east', 'south', 'west']])]
            if state['thermo']:
                agents[0].update(sensorCodes=['thermostat.temperature', 'thermostat.target', 'thermostat.limits'],
                                 actionCodes=['thermostat.refrigeration.on', 'thermostat.refrigeration.off'])
            if state['rescue']:
                agents += [dict(roleCode='SANTA', agentTypeId=4,
                                actionCodes=['grid.rescue.validate', 'grid.rescue.deliver'], sensorCodes=[]),
                           dict(roleCode='RUDOLPH', agentTypeId=5,
                                actionCodes=['grid.rescue.next-objective'], sensorCodes=['grid.rescue.objective'])]
            self.reply({'agents': agents})
        elif '/actions/' in self.path:
            role = int(self.path.split('/agents/')[1].split('/')[0])
            self.reply(state['last'][role])
        else:
            self.reply()

    def do_POST(self):
        body = self.rfile.read(int(self.headers.get('Content-Length', 0)))
        body = json.loads(body) if body else {}
        state['calls'][self.path.split('/')[-1]] += 1
        if self.path.endswith('/runs'):
            self.reply()
        elif '/perceptions/' in self.path:
            if state['rescue'] and not state['validated']:
                self.reply({'code': 'RESCUE_VALIDATION_REQUIRED'}, 409)
                return
            sensor = self.path.rsplit('/', 1)[1]
            role = int(self.path.split('/agents/')[1].split('/')[0]) if '/agents/' in self.path else state['principal']
            expected = 5 if sensor == 'grid.rescue.objective' else state['principal']
            if role != expected:
                self.reply({'code': 'PARTICIPANT_NOT_FOUND'}, 404)
                return
            values = {
                'thermostat.temperature': dict(celsius=25),
                'thermostat.target': dict(celsius=20),
                'thermostat.limits': dict(lower=15, upper=30),
                'grid.position': dict(x=state['x'], y=0),
                'grid.target': dict(x=4, y=0),
                'grid.energy': dict(mode='FINITE', remaining=100-state['x']),
                'grid.bumpers': dict(north=True, east=False, south=True, west=state['x'] == 0),
                'grid.rescue.objective': dict(kind='REINDEER' if state['objective'] == 1 else 'CABIN',
                                              id=state['objective'], x=state['objective']*2, y=0),
            }
            self.reply(dict(sensorId=sensor, value=values[sensor],
                            control=dict(runId=42, runStatus=state['status'])))
        elif self.path.endswith('/actions'):
            role = int(self.path.split('/agents/')[1].split('/')[0]) if '/agents/' in self.path else state['principal']
            code = body['actionCode']
            state['action_id'] += 1
            if code.startswith('thermostat.refrigeration.'):
                state['status'] = 'SUCCEEDED'
            elif code == 'grid.move.east':
                state['x'] += 1
                state['moves'] += 1
                if not state['rescue'] and state['x'] == 4:
                    state['status'] = 'SUCCEEDED'
            elif code == 'grid.rescue.validate':
                state['validated'] = True
            elif code == 'grid.rescue.next-objective':
                if body['request']['kind'] == 'CONFIRM':
                    if body['request']['objectiveId'] != 1 or state['x'] != 2:
                        raise AssertionError('Confirmación de rescate incorrecta')
                    state['objective'] = 2
            elif code == 'grid.rescue.deliver':
                if state['x'] != 4 or state['objective'] != 2:
                    raise AssertionError('Entrega incorrecta')
                state['status'] = 'SUCCEEDED'
            else:
                raise AssertionError(code)
            result = dict(actionId=state['action_id'], actionStatus='APPLIED', input=body,
                          control=dict(runId=42, runStatus=state['status']))
            state['last'][role] = result
            if state['lose'] and code == 'grid.move.east':
                state['lose'] = False
                self.reply({'code': 'RESULT_UNCONFIRMED', 'message': 'Simulated lost result'}, 503)
            else:
                self.reply(result)
        elif self.path.endswith('/close'):
            state['status'] = 'INTERRUPTED'
            self.reply()
        else:
            raise AssertionError(self.path)


def main():
    cp = f'{repo}/JADE/lib/jade.jar:{project}/lib/gson-2.11.0.jar'
    with tempfile.TemporaryDirectory(prefix='clench-http-integration-') as tmp:
        classes = Path(tmp)/'classes'
        sources = list((project/'src').rglob('*.java')) + list((project/'test').rglob('*.java'))
        subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', cp, '-d', str(classes),
                        *map(str, sources)], check=True)
        server = ThreadingHTTPServer(('127.0.0.1', 0), API)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        try:
            for mode, lose in [('thermo', False), ('grid', False), ('grid', True), ('rescue', False), ('rescue', True)]:
                rescue, thermo = mode == 'rescue', mode == 'thermo'
                state.clear()
                state.update(rescue=rescue, thermo=thermo, principal=3 if rescue else 1 if thermo else 2,
                             lose=lose, status='ACTIVE', x=0, objective=1,
                             validated=False, action_id=-1, moves=0, last={}, calls=collections.Counter())
                with socket.socket() as sock:
                    sock.bind(('127.0.0.1', 0))
                    jade_port = sock.getsockname()[1]
                env = dict(os.environ, DBA_LAB_URL=f'http://127.0.0.1:{server.server_port}', DBA_TOKEN='local-test')
                try:
                    process = subprocess.run(['java', '-Djava.awt.headless=true', '-cp', str(classes)+':'+cp,
                                          'entorno.HttpIntegrationProbe', str(jade_port), mode],
                                         env=env, cwd=tmp, capture_output=True, text=True, timeout=25)
                except subprocess.TimeoutExpired as exc:
                    raise AssertionError((exc.stdout or b'').decode() + (exc.stderr or b'').decode()) from exc
                output = process.stdout + process.stderr
                assert process.returncode == 0 and 'INTEGRATION_SUCCEEDED' in output, output
                if thermo:
                    assert state['moves'] == 0 and state['action_id'] == 0, output
                    assert state['calls']['thermostat.temperature'] == 1, dict(state['calls'])
                    assert 'Tipo: TEMPERATURA' in output, output
                    print('PASS HTTP + JADE: termostato, acción inicial cero y temperatura objetivo.', flush=True)
                    continue
                if not rescue:
                    assert state['last'][state['principal']]['actionId'] == 3, output
                assert state['moves'] == 4 and state['x'] == 4, output
                assert 'Pasos: 4' in output and 'Energía restante: 96' in output, output
                assert state['calls']['grid.position'] == (2 if lose else 1), dict(state['calls'])
                assert state['calls']['grid.energy'] == (2 if lose else 1), dict(state['calls'])
                print(f'PASS HTTP + JADE: rescue={rescue}, respuesta perdida={lose}; 4 movimientos; '
                      f'posición={state["calls"]["grid.position"]}, energía={state["calls"]["grid.energy"]}.', flush=True)
        finally:
            server.shutdown()
            server.server_close()


if __name__ == '__main__':
    main()
