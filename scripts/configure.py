import os,re,xml.etree.ElementTree as E
from urllib.parse import urlsplit
from pathlib import Path
url=os.environ['SITE_URL']; name=os.environ['APP_NAME']; pkg=os.environ['PACKAGE_ID']; version=os.environ['VERSION_NAME']; code=os.environ['VERSION_CODE']
u=urlsplit(url)
if u.scheme!='https' or not u.hostname or u.username or u.password or any(c.isspace() for c in url): raise ValueError('HTTPS URL required')
if not re.fullmatch(r'[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+',pkg): raise ValueError('Invalid package ID')
if not re.fullmatch(r'\d+(\.\d+){1,3}',version) or not code.isdigit() or not 1<=int(code)<=2100000000: raise ValueError('Invalid version')
if not name.strip() or len(name)>60: raise ValueError('Invalid name')
r=E.Element('resources')
for k,v in [('app_name',name),('website_url',url)]: E.SubElement(r,'string',name=k).text='"'+v.replace('\\','\\\\').replace('"','\\"')+'"'
E.ElementTree(r).write('app/src/main/res/values/strings.xml',encoding='utf-8')
p=Path('app/build.gradle'); s=p.read_text().replace('com.example.websiteapp',pkg).replace("versionName '1.0.0'",f"versionName '{version}'").replace('versionCode 1',f'versionCode {int(code)}');p.write_text(s)
