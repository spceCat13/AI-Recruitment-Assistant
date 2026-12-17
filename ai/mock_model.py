"""Deterministic analysis for the presentation. No network or model weights."""
import re

SKILLS = {
    "Java": r"java", "Spring Boot": r"spring[\s-]+boot", "PostgreSQL": r"postgres(?:ql)?",
    "Python": r"python", "SQL": r"sql", "Docker": r"docker", "Git": r"git",
    "REST": r"rest(?:ful)?", "JUnit": r"junit", "React": r"react(?:\.js)?",
    "TypeScript": r"typescript", "JavaScript": r"javascript", "MySQL": r"mysql",
    "Kubernetes": r"kubernetes|k8s", "FastAPI": r"fastapi", "Kafka": r"kafka",
    "Excel": r"excel", "Jira": r"jira", "Selenium": r"selenium", "Linux": r"linux"
}
NUM = {'один':1,'одного':1,'два':2,'двух':2,'три':3,'трех':3,'трёх':3,
       'четыре':4,'четырех':4,'четырёх':4,'пять':5,'пяти':5,'шесть':6,'семь':7}
YEARS = re.compile(r'\b(\d{1,2}|'+'|'.join(NUM)+r')\s*(?:лет|год(?:а)?|года|years?)\b',re.I)
def years(text):
    m=YEARS.search(text.lower())
    if not m:return None
    value=m[1]
    return int(value) if value.isdigit() else NUM[value]

def contains(pattern,text):
    return re.search(r'(?<!\w)(?:'+pattern+r')(?!\w)',text,re.I)

def evaluate(c,lines):
    def result(status,reason,quote=None):
        return dict(criterionId=c['id'],status=status,explanation=reason,quote=quote)
    requirement=c['text'].strip()
    required=years(requirement)
    skills=[(name,pat) for name,pat in SKILLS.items() if contains(pat,requirement)]
    if not skills:
        skills=[(requirement,re.escape(requirement))]
    if re.search(r'\bили\b',requirement,re.I):
        return result('INSUFFICIENT_DATA','Альтернативные требования нужно проверить вручную.')
    missing=[]
    evidence=[]
    for name,pattern in skills:
        matches=[line for line in lines if contains(pattern,line)]
        if not matches:
            missing.append(name)
            continue
        for line in matches:
            if re.search(r'\bне\s+(?:работал|использовал|знаю|применял|владею)|нет опыта',line,re.I):
                return result('NOT_MATCHED',f'В резюме указано отсутствие опыта с {name}.',line)
        if required is not None:
            found=[(years(line),line) for line in matches if years(line) is not None]
            if not found:
                missing.append('стаж по '+name)
                continue
            n,line=max(found)
            if n<required:
                return result('NOT_MATCHED',f'{name}. Указанный стаж в годах — {n}, требуется минимум {required}.',line)
            evidence.append(line)
        else:
            evidence.append(matches[0])
    if missing:
        return result('INSUFFICIENT_DATA','Не удалось подтвердить '+', '.join(missing)+'.')
    return result('MATCHED','В резюме найдены упоминания '+', '.join(n for n,_ in skills)+'.',evidence[0])

def analyze(payload):
    text=payload['resumeText'].strip()
    if 'criteria' not in payload:
        m=re.search(r'(?im)^(?:ФИО|Имя|Кандидат)\s*:\s*([^.\n\r,;]{2,150})',text)
        first=text.splitlines()[0].strip().split('.')[0]
        name=m[1].strip() if m else first if re.fullmatch(r'[А-ЯЁ][а-яё-]+(?: [А-ЯЁ][а-яё-]+){1,2}',first) else None
        return {'candidateName':name}
    lines=[s.strip() for s in re.split(r'(?<=[.!?])\s+|[\r\n]+',text) if s.strip()]
    return {'results':[evaluate(c,lines) for c in payload['criteria']]}

if __name__=='__main__':
    import json
    from http.server import BaseHTTPRequestHandler, HTTPServer
    class Handler(BaseHTTPRequestHandler):
        def reply(self,status,obj):
            body=json.dumps(obj,ensure_ascii=False).encode()
            self.send_response(status)
            self.send_header('Content-Type','application/json; charset=utf-8')
            self.send_header('Content-Length',str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        def do_GET(self):
            self.reply(200,{'mode':'mock'}) if self.path=='/health' else self.send_error(404)
        def do_POST(self):
            if self.path not in ('/internal/evaluations','/internal/resume-metadata'):
                return self.send_error(404)
            try:
                if self.headers.get('Transfer-Encoding','').lower()=='chunked':
                    body=bytearray()
                    while True:
                        n=int(self.rfile.readline(128).split(b';')[0].strip(),16)
                        if n<0 or len(body)+n>16000000:raise ValueError()
                        if not n:
                            self.rfile.readline(8192)
                            break
                        body.extend(self.rfile.read(n))
                        if self.rfile.read(2)!=b'\r\n':raise ValueError()
                else:
                    length=int(self.headers.get('Content-Length','0'))
                    if not 0<length<=16000000:raise ValueError()
                    body=self.rfile.read(length)
                data=json.loads(body)
                if not data['resumeText'].strip():raise ValueError()
                if self.path.endswith('evaluations') and not data['criteria']:raise ValueError()
                self.reply(200,analyze(data))
            except (ValueError,KeyError,TypeError,AttributeError,IndexError):
                self.reply(400,{'code':'INVALID_REQUEST','message':'Проверьте данные запроса.'})
    HTTPServer(('127.0.0.1',8000),Handler).serve_forever()
