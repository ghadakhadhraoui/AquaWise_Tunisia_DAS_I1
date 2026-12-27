import { Component } from '@angular/core';
import { WorkspaceShell } from './layout/workspace-shell';

@Component({
  selector: 'app-root',
  imports: [WorkspaceShell],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {}
