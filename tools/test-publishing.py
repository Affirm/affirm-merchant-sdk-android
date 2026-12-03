#!/usr/bin/env python3
"""Exercise the real Gradle publishing script without Android or network uploads."""
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory(prefix='affirm-publishing-') as directory:
    root = Path(directory)
    module = root / 'affirm'
    module.mkdir()
    (root / 'settings.gradle').write_text("include ':affirm'\n")
    (root / 'gradle.properties').write_text("VERSION_NAME=9.8.7\n")
    for name in ('maven-push.gradle', 'publish-parameters.gradle'):
        (module / name).write_bytes((ROOT / 'affirm' / name).read_bytes())
    (module / 'build.gradle').write_text("""
apply plugin: 'java'
ext.android = [sourceSets: [main: [java: [srcDirs: [file('src/main/java')]]]]]
apply from: 'maven-push.gradle'
""")
    bin_dir = root / 'bin'
    bin_dir.mkdir()
    curl = bin_dir / 'curl'
    curl.write_text("""#!/usr/bin/env python3
import base64, os, sys
from pathlib import Path
args = sys.argv[1:]
assert '--fail' in args
assert '--connect-timeout' in args and '--max-time' in args
assert 'https://ossrh-staging-api.central.sonatype.com/manual/upload/defaultRepository/com.affirm?publishing_type=automatic' in args
assert not any('Authorization' in arg or 'test-password' in arg for arg in args)
expected = base64.b64encode(b'test-user:test-password').decode()
assert sys.stdin.read() == 'header = "Authorization: Bearer ' + expected + '"\\n'
Path(os.environ['CURL_CALLED']).write_text('called')
sys.exit(int(os.environ.get('CURL_EXIT', '0')))
""")
    curl.chmod(0o755)
    called = root / 'curl-called'
    env = dict(os.environ, PATH=str(bin_dir) + os.pathsep + os.environ['PATH'],
               CURL_CALLED=str(called))
    cases = [
        ('release transfer', True, '0', [], True, True),
        ('HTTP failure fails Gradle', True, '22', [], False, True),
        ('missing token fails before curl', False, '0', [], False, False),
        ('snapshot skips Portal', False, '0', ['-PsdkVersion=9.8.8-SNAPSHOT'], True, False),
        ('invalid version fails before curl', True, '0', ['-PsdkVersion=37'], False, False),
    ]
    for name, credentials, exit_code, extra, success, expect_curl in cases:
        if called.exists():
            called.unlink()
        # Stale local POM/version fields must not replace committed SDK metadata.
        properties = 'VERSION_NAME=37\nGROUP=wrong.group\nPOM_ARTIFACT_ID=wrong-artifact\n'
        if credentials:
            properties += 'NEXUS_USERNAME=test-user\nNEXUS_PASSWORD=test-password\n'
        (module / 'gradle.properties').write_text(properties)
        env['CURL_EXIT'] = exit_code
        result = subprocess.run(
            [str(ROOT / 'gradlew'), '-p', str(root), ':affirm:uploadToPortal',
             '-Ppublishing_type=automatic', '--offline', '--no-daemon', '--console=plain',
             *extra], env=env, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        assert (result.returncode == 0) == success, (name, result.stdout)
        assert called.exists() == expect_curl, (name, result.stdout)
        assert 'test-password' not in result.stdout, name
        if name == 'release transfer':
            assert 'com.affirm:affirm-android-sdk:9.8.7' in result.stdout
        print('PASS:', name, flush=True)

    # A fully qualified upload task must require signing even without credentials.
    # Dry-run only: no task actions, signing or remote uploads execute.
    with (module / 'build.gradle').open('a') as stream:
        stream.write("""
gradle.taskGraph.whenReady {
    println "SIGNING_REQUIRED=" + project.extensions.getByName('signing').required
}
""")
    result = subprocess.run(
        [str(ROOT / 'gradlew'), '-p', str(root), ':affirm:uploadArchives',
         '--dry-run', '--offline', '--no-daemon', '--console=plain'],
        env=env, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    assert result.returncode == 0, result.stdout
    assert 'SIGNING_REQUIRED=true' in result.stdout, result.stdout
    print('PASS: qualified release upload requires signing', flush=True)

    sources = module / 'src/main/java/com/affirm'
    sources.mkdir(parents=True)
    (sources / 'Example.java').write_text('package com.affirm; class Example {}')
    (sources / 'ExampleKt.kt').write_text('package com.affirm\nclass ExampleKt')
    result = subprocess.run(
        [str(ROOT / 'gradlew'), '-p', str(root), ':affirm:androidSourcesJar',
         '--offline', '--no-daemon', '--console=plain'],
        env=env, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    assert result.returncode == 0, result.stdout
    jars = list((module / 'build/libs').glob('*sources.jar'))
    assert len(jars) == 1, jars
    with zipfile.ZipFile(str(jars[0])) as archive:
        assert 'com/affirm/Example.java' in archive.namelist()
        assert 'com/affirm/ExampleKt.kt' in archive.namelist()
    print('PASS: source archive includes Java and Kotlin APIs', flush=True)
