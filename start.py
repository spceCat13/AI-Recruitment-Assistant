"""Launch an isolated local Hireville instance. Python 3.10+, Windows, Java 21, PostgreSQL."""
from pathlib import Path
import os, sys, secrets, subprocess as sp, shutil, socket, time, json, urllib.request
ROOT=Path(__file__).resolve().parent
os.chdir(ROOT)
work=ROOT/'runtime'/'show'
work.parent.mkdir(exist_ok=True)
work.mkdir(exist_ok=True)
pgdata=work/'pg'
port=55483
site='http://127.0.0.1:8080'
signal=work/'stop'
if '--stop' in sys.argv:
    signal.touch()
    sys.exit('Stop requested.')
real='--ai' in sys.argv or os.getenv('AI_MODE','mock')=='ollama'

jar=next((ROOT/'backend/build/libs').glob('*SNAPSHOT.jar'),None)
if not jar or not (ROOT/'frontend/dist/index.html').exists():
    sys.exit('Build the frontend and backend first. See README.md.')
pg=next((d for d in (Path(os.environ.get('PG_BIN','__unset__')), *[Path(r'C:\Program Files\PostgreSQL')/str(v)/'bin' for v in (19,18,17,16,15)]) if (d/'pg_ctl.exe').exists()),None)
if not pg or not shutil.which('java'):
    sys.exit('Install Java 21 and PostgreSQL, or set PG_BIN to the directory with pg_ctl.exe.')
def free(number):
    with socket.socket() as s:
        try: s.bind(('127.0.0.1',number))
        except OSError: sys.exit(f'Port {number} is busy. Stop the previous copy first.')
def get(url,timeout=3):
    with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(url,timeout=timeout) as response:
        return response.read()
def wait_for(process,url,seconds):
    for _ in range(seconds*2):
        if process.poll() is not None: raise RuntimeError('Process exited. Check the log above.')
        try: get(url);return
        except OSError: time.sleep(.5)
    raise RuntimeError('Startup timeout: '+url)
def cmd(tool,*args):
    sp.run([pg/(tool+'.exe'),*args],env=env,check=True,stdin=sp.DEVNULL)
def stop(process):
    if process and process.poll() is None:
        process.terminate()
        try: process.wait(timeout=10)
        except sp.TimeoutExpired: process.kill();process.wait()
free(port)
free(8080)
env={k:v for k,v in os.environ.items() if not k.upper().startswith(('PG','SPRING_','HIREVILLE_','APP_AI_','APP_MAIL_'))}
env.update(PGCLIENTENCODING='UTF8',PGUSER='hireville',PGHOST='127.0.0.1',PGPORT=str(port),PGDATABASE='postgres',NO_PROXY='localhost,127.0.0.1')
free(8000)
signal.unlink(missing_ok=True)
if real:
    if not (ROOT/'ai/.venv/Scripts/python.exe').exists(): sys.exit('Run setup-ai.cmd first.')
    model=env.setdefault('OLLAMA_MODEL','qwen2.5:7b')
    env['OLLAMA_BASE_URL']='http://127.0.0.1:11434'
    try: models=json.loads(get(env['OLLAMA_BASE_URL']+'/api/tags'))['models']
    except OSError: sys.exit('Start Ollama first.')
    if not any(m['name']==model for m in models): sys.exit('Run ollama pull '+model)
key=work/'password'
if not key.exists():
    if pgdata.exists(): sys.exit('Missing runtime password. Use a fresh unpacked copy.')
    key.write_text(secrets.token_hex(24),encoding='ascii')
env['PGPASSWORD']=key.read_text(encoding='ascii').strip()
if not (pgdata/'PG_VERSION').exists():
    cmd('initdb','-D',pgdata,'-U','hireville','-E','UTF8','--locale=C','--auth=scram-sha-256','--pwfile='+str(key))
db=False
ai=java=None
try:
    cmd('pg_ctl','-D',pgdata,'-l',work/'postgres.log','-o',f'-h 127.0.0.1 -p {port}','-w','start')
    db=True
    if not (work/'ready').exists():
        cmd('psql','-X','-v','ON_ERROR_STOP=1','-f','db/schema.sql','-f','db/fixtures.sql')
        (work/'ready').touch()
    app_password=secrets.token_hex(24)
    grants="""DO $$ BEGIN IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname='hv_app') THEN
      CREATE ROLE hv_app LOGIN; END IF; END $$;
      ALTER ROLE hv_app PASSWORD '%s';
      GRANT USAGE ON SCHEMA public TO hv_app;
      GRANT SELECT ON ALL TABLES IN SCHEMA public TO hv_app;
      GRANT INSERT,UPDATE,DELETE ON users, resumes, vacancies, vacancy_criteria, checks,
      check_criteria, check_resumes, accepted_candidates, hh_sources, notifications TO hv_app;
      GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO hv_app;
    """ % app_password
    sp.run([pg/'psql.exe','-X','-v','ON_ERROR_STOP=1'],input=grants.encode(),env=env,check=True)
    env.pop('PGPASSWORD')
    env['AI_MODE']='ollama' if real else 'mock'
    if real or (ROOT/'ai/.venv/installed').exists():
        ai=sp.Popen([ROOT/'ai/.venv/Scripts/python.exe','-m','uvicorn','main:app','--host','127.0.0.1','--port','8000'],cwd=ROOT/'ai',env=env)
        wait_for(ai,'http://127.0.0.1:8000/openapi.json',40)
    else:
        ai=sp.Popen([sys.executable,'-u','mock_model.py'],cwd=ROOT/'ai',env=env)
        wait_for(ai,'http://127.0.0.1:8000/health',10)
    env.update(SPRING_DATASOURCE_URL=f'jdbc:postgresql://127.0.0.1:{port}/postgres',
        SPRING_DATASOURCE_USERNAME='hv_app',SPRING_DATASOURCE_PASSWORD=app_password,
        APP_AI_MODE='http',APP_AI_BASE_URL='http://127.0.0.1:8000',
        SPRING_MAIL_PORT='1',SERVER_ADDRESS='127.0.0.1',SERVER_PORT='8080',SPRING_WEB_RESOURCES_STATIC_LOCATIONS='file:./frontend/dist/',
        APP_MAIL_CHECK_LINK_TEMPLATE=site+'/api/checks/{id}')
    print('Evaluation:', 'FastAPI + Ollama' if real else 'Python HTTP mock',flush=True)
    java=sp.Popen(['java','-jar',jar],env=env)
    wait_for(java,site+'/',100)
    print('OPEN '+site+'   admin / 1    |    Ctrl+C to stop',flush=True)
    while java.poll() is None and not signal.exists():
        if ai.poll() is not None: raise RuntimeError('Python service stopped.')
        time.sleep(1)
except KeyboardInterrupt:
    pass
finally:
    stop(java)
    stop(ai)
    if db: cmd('pg_ctl','-D',pgdata,'-m','fast','-w','stop')
