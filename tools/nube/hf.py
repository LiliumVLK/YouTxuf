"""Copia de respaldo del catálogo en Hugging Face (dataset público «youtxuf-catalogo» de la cuenta del token).
Uso: HF_TOKEN=… python3 hf.py carpeta_con_los_archivos"""
import os, sys
from huggingface_hub import HfApi

api = HfApi(token=os.environ["HF_TOKEN"])
user = api.whoami()["name"]
repo = f"{user}/youtxuf-catalogo"
api.create_repo(repo, repo_type="dataset", private=False, exist_ok=True)
d = sys.argv[1]
names = sorted(f for f in os.listdir(d) if f.startswith("nube-"))
readme = ("---\nlicense: cc0-1.0\npretty_name: Catálogo de MusicBrainz para YouTxuf\n---\n"
          "Discos y canciones de [MusicBrainz](https://musicbrainz.org) (datos CC0) preparados para que YouTxuf "
          "busque leyendo solo los trozos que necesita. Copia de respaldo de las descargas de GitHub; se rehace cada mes.\n")
api.upload_file(path_or_fileobj=readme.encode(), path_in_repo="README.md", repo_id=repo, repo_type="dataset", commit_message="Descripción")
# primero los archivos nuevos (con su fecha en el nombre); después nube.json, que dice cuáles valen; luego fuera los viejos
api.upload_folder(folder_path=d, repo_id=repo, repo_type="dataset", allow_patterns=names, commit_message="Catálogo nuevo")
api.upload_file(path_or_fileobj=os.path.join(d, "nube.json"), path_in_repo="nube.json", repo_id=repo, repo_type="dataset", commit_message="Versión del catálogo")
for f in api.list_repo_files(repo, repo_type="dataset"):
    if f.startswith("nube-") and f not in names:
        api.delete_file(f, repo_id=repo, repo_type="dataset", commit_message="Fuera la versión anterior")
print("Listo: https://huggingface.co/datasets/" + repo + "/resolve/main/")
